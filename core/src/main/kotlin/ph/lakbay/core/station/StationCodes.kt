package ph.lakbay.core.station

import ph.lakbay.core.QrSigner
import ph.lakbay.core.QrWindow
import ph.lakbay.core.api.ApiError
import ph.lakbay.core.api.ApiResult

/** What a tablet keeps after it has paired. The secret is hex, exactly as the server sent it. */
data class PairedStation(
    val stationId: String,
    val landmarkId: String,
    val landmarkName: String,
    val secretHex: String,
)

/** What the station app asks of the server: trade a pairing code for a secret, and read the clock. */
interface StationApi {
    fun pair(code: String): ApiResult<PairedStation>

    fun serverTimeMillis(): ApiResult<Long>
}

/** Pairing codes are typed by hand: ignore case, spaces and dashes (the same rule as the server). */
object PairingCode {
    fun normalise(text: String): String = text.filter { it in '0'..'9' || it in 'a'..'z' || it in 'A'..'Z' }.uppercase()

    fun isPlausible(text: String): Boolean = normalise(text).length >= MIN_LENGTH

    private const val MIN_LENGTH = 8
}

/** Plain sentences for the station screens. */
object StationMessages {
    fun forPairing(error: ApiError): String =
        when (error) {
            ApiError.WRONG_CODE -> "That code is wrong, used or out of date. Ask an admin for a new one."
            ApiError.NETWORK -> "No connection. Check the internet and try again."
            ApiError.NOT_CONFIGURED -> "This build is not connected to a server."
            else -> "Pairing did not work. Try again."
        }

    const val WRONG_PIN = "Wrong PIN."

    fun waitForPin(seconds: Long): String = "Too many tries. Wait $seconds seconds."
}

/** The code the tablet shows, and when it changes. */
class StationCodes(
    station: PairedStation,
) {
    private val stationId = station.stationId
    private val signer = QrSigner(Hex.decode(station.secretHex))

    fun codeAt(timeMillis: Long): String = signer.changing(stationId, timeMillis)

    companion object {
        /** Milliseconds until the code changes. Always from 1 to 15000. */
        fun millisToNextCode(timeMillis: Long): Long {
            val windowMillis = QrWindow.SECONDS * 1000L
            return windowMillis - Math.floorMod(timeMillis, windowMillis)
        }
    }
}

/**
 * The tablet's clock, kept right by asking the server. It needs the internet only for this (spec section 8).
 * [offsetMillis] is what to add to the tablet's own time to get the server's time.
 */
class StationClock(
    val offsetMillis: Long = 0L,
) {
    fun now(localMillis: Long): Long = localMillis + offsetMillis

    companion object {
        /** Assumes the server read its clock halfway between the tablet's two readings. */
        fun fromServer(
            serverMillis: Long,
            localBefore: Long,
            localAfter: Long,
        ): StationClock = StationClock(serverMillis - (localBefore + (localAfter - localBefore) / 2))
    }
}
