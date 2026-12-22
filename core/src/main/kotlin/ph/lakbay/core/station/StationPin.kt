package ph.lakbay.core.station

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * The staff PIN (an addition to the spec): set when the tablet is paired, asked for on long-press.
 * Only a salted hash is stored on the tablet, never the PIN itself.
 */
object StationPin {
    const val MIN_LENGTH = 4
    const val MAX_LENGTH = 8
    private const val ITERATIONS = 120_000
    private const val HASH_BITS = 256
    private const val SALT_BYTES = 16
    private val digits = Regex("[0-9]+")

    fun isValid(pin: String): Boolean = pin.length in MIN_LENGTH..MAX_LENGTH && digits.matches(pin)

    /** A new random salt, as hex. */
    fun newSalt(random: SecureRandom = SecureRandom()): String =
        Hex.encode(ByteArray(SALT_BYTES).also(random::nextBytes))

    fun hash(
        pin: String,
        saltHex: String,
    ): String {
        val spec = PBEKeySpec(pin.toCharArray(), Hex.decode(saltHex), ITERATIONS, HASH_BITS)
        try {
            return Hex.encode(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded)
        } finally {
            spec.clearPassword()
        }
    }

    fun matches(
        pin: String,
        saltHex: String,
        hashHex: String,
    ): Boolean =
        isValid(pin) &&
            MessageDigest.isEqual(
                hash(pin, saltHex).toByteArray(Charsets.US_ASCII),
                hashHex.toByteArray(Charsets.US_ASCII),
            )
}

/** Slows down guessing at the PIN: after [maxTries] wrong tries the gate stays shut for [lockMillis]. */
class PinGate(
    private val maxTries: Int = 5,
    private val lockMillis: Long = 30_000L,
) {
    private var wrong = 0
    private var shutUntil = 0L

    /** Milliseconds left before another try is allowed, or 0. */
    fun waitMillis(nowMillis: Long): Long = (shutUntil - nowMillis).coerceAtLeast(0L)

    fun recordWrong(nowMillis: Long) {
        wrong++
        if (wrong >= maxTries) {
            wrong = 0
            shutUntil = nowMillis + lockMillis
        }
    }

    fun recordRight() {
        wrong = 0
        shutUntil = 0L
    }
}
