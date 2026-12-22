package ph.lakbay.core.scan

import ph.lakbay.core.ClaimStatus

/** The reason shown for 4 seconds after a refused scan (spec section 5). Plain words, no codes. */
object ScanMessages {
    const val REASON_SECONDS = 4

    fun reason(status: ClaimStatus): String =
        when (status) {
            ClaimStatus.RATE_LIMITED -> "Too many tries. Wait a minute."
            ClaimStatus.INVALID -> "This is not a Lakbay code."
            ClaimStatus.ALREADY_EARNED -> "You already have this medal."
            ClaimStatus.CLOSED -> "This landmark is closed for now."
            ClaimStatus.EXPIRED -> "That code has expired. Scan the screen again."
            ClaimStatus.NO_LOCATION -> "Your location could not be read."
            ClaimStatus.MOCK_LOCATION -> "Turn off fake location apps."
            ClaimStatus.WEAK_LOCATION -> "Your GPS signal is weak. Move into the open."
            ClaimStatus.TOO_FAR -> "You are too far from the landmark."
            ClaimStatus.AWARDED -> ""
        }

    const val NO_CONNECTION = "No connection. Try again."
}
