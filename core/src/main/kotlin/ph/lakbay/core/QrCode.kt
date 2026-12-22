package ph.lakbay.core

import java.security.MessageDigest
import java.util.Base64
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * QR code format (spec section 6).
 *
 * ```
 * Changing (tablet):  LKB1.<station uuid>.<window>.<signature>
 * Printed (sign):     LKP1.<station uuid>.<signature>
 * ```
 *
 * The signature is the first 16 bytes of HMAC-SHA256(secret, everything before the last dot), written as
 * base64url without padding (22 characters). The secret is 32 random bytes per station. It lives only on the
 * server and on that station's tablet, never in the visitor app. The visitor app only needs [QrParser].
 */
sealed interface QrCode {
    /** Lower-case station uuid. */
    val stationId: String

    /** The 22-character signature exactly as it appears in the code. */
    val signature: String

    /** The text the signature covers: everything before the last dot. */
    val signedText: String

    /** Full text of the code. */
    val text: String get() = "$signedText.$signature"

    data class Changing(
        override val stationId: String,
        val window: Long,
        override val signature: String,
    ) : QrCode {
        override val signedText: String get() = "$CHANGING_PREFIX.$stationId.$window"
    }

    data class Printed(
        override val stationId: String,
        override val signature: String,
    ) : QrCode {
        override val signedText: String get() = "$PRINTED_PREFIX.$stationId"
    }

    companion object {
        const val CHANGING_PREFIX = "LKB1"
        const val PRINTED_PREFIX = "LKP1"
    }
}

/** The 15-second windows that make the tablet's code change (spec section 6). */
object QrWindow {
    const val SECONDS = 15L

    /** Oldest accepted age: the code is accepted until this many windows after it was made. */
    const val MAX_AGE_WINDOWS = 2L

    /** Newest accepted age: a code may be one window ahead of the server clock. */
    const val MAX_AHEAD_WINDOWS = 1L

    /** `floor(unix_seconds / 15)`, for a time in milliseconds. Correct for times before 1970 too. */
    fun of(timeMillis: Long): Long = Math.floorDiv(Math.floorDiv(timeMillis, 1000L), SECONDS)

    /** `current window - window` must be from -1 to 2. Anything else is expired. */
    fun isAccepted(
        currentWindow: Long,
        window: Long,
    ): Boolean {
        val age =
            try {
                Math.subtractExact(currentWindow, window)
            } catch (e: ArithmeticException) {
                return false // a gap too big for a Long is far outside the accepted age
            }
        return age in -MAX_AHEAD_WINDOWS..MAX_AGE_WINDOWS
    }
}

/** Strict parser. Anything that is not exactly a Lakbay code returns null, so the server can answer `invalid`. */
object QrParser {
    private val uuid = Regex("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")
    private val window = Regex("0|[1-9][0-9]{0,14}")
    private val signature = Regex("[A-Za-z0-9_-]{22}")

    fun parse(text: String): QrCode? {
        val parts = text.split('.')
        return when {
            parts.size == 4 && parts[0] == QrCode.CHANGING_PREFIX -> parseChanging(parts)
            parts.size == 3 && parts[0] == QrCode.PRINTED_PREFIX -> parsePrinted(parts)
            else -> null
        }
    }

    private fun parseChanging(parts: List<String>): QrCode? {
        val (_, station, windowText, sig) = parts
        if (!uuid.matches(station) || !window.matches(windowText) || !signature.matches(sig)) return null
        return QrCode.Changing(station, windowText.toLong(), sig)
    }

    private fun parsePrinted(parts: List<String>): QrCode? {
        val (_, station, sig) = parts
        if (!uuid.matches(station) || !signature.matches(sig)) return null
        return QrCode.Printed(station, sig)
    }

    /** True if the text starts like a Lakbay code. The visitor app only filters on this; the server decides. */
    fun looksLikeLakbay(text: String): Boolean =
        text.startsWith("${QrCode.CHANGING_PREFIX}.") || text.startsWith("${QrCode.PRINTED_PREFIX}.")
}

/** Makes and checks signatures. Used by the station app (sign), the tests, and as the reference for the server SQL. */
class QrSigner(
    secret: ByteArray,
) {
    private val key = SecretKeySpec(secret.copyOf(), HMAC)

    init {
        require(secret.size == SECRET_BYTES) { "A station secret is exactly $SECRET_BYTES bytes" }
    }

    /** The code a tablet shows at [timeMillis]. */
    fun changing(
        stationId: String,
        timeMillis: Long,
    ): String = seal(QrCode.Changing(stationId, QrWindow.of(timeMillis), ""))

    /** The code printed on a sign. It never changes. */
    fun printed(stationId: String): String = seal(QrCode.Printed(stationId, ""))

    /** The signature for [signedText], as 22 characters of base64url without padding. */
    fun sign(signedText: String): String {
        val mac = Mac.getInstance(HMAC).apply { init(key) }
        val digest = mac.doFinal(signedText.toByteArray(Charsets.UTF_8)).copyOf(SIGNATURE_BYTES)
        return Base64.getUrlEncoder().withoutPadding().encodeToString(digest)
    }

    /**
     * Returns the parsed code if the text is well formed and the signature is right, otherwise null.
     * It compares the signature text itself in constant time, so a different spelling of the same bytes
     * (the last character carries two spare bits) is refused. Age is checked separately with [QrWindow].
     */
    fun verify(text: String): QrCode? {
        val code = QrParser.parse(text) ?: return null
        val expected = sign(code.signedText).toByteArray(Charsets.US_ASCII)
        val given = code.signature.toByteArray(Charsets.US_ASCII)
        return if (MessageDigest.isEqual(expected, given)) code else null
    }

    private fun seal(unsigned: QrCode): String {
        val sig = sign(unsigned.signedText)
        return "${unsigned.signedText}.$sig"
    }

    companion object {
        const val SECRET_BYTES = 32
        const val SIGNATURE_BYTES = 16
        private const val HMAC = "HmacSHA256"
    }
}
