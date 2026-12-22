package ph.lakbay.core

import kotlin.math.min

/** Every answer a claim can get (spec section 7). [wire] is the text the server returns. */
enum class ClaimStatus(
    val wire: String,
) {
    RATE_LIMITED("rate_limited"),
    INVALID("invalid"),
    ALREADY_EARNED("already_earned"),
    CLOSED("closed"),
    EXPIRED("expired"),
    NO_LOCATION("no_location"),
    MOCK_LOCATION("mock_location"),
    WEAK_LOCATION("weak_location"),
    TOO_FAR("too_far"),
    AWARDED("awarded"),
    ;

    companion object {
        fun fromWire(text: String): ClaimStatus? = entries.firstOrNull { it.wire == text }
    }
}

/** What the phone reports about where it is. Missing values are never trusted. */
data class Fix(
    val latitude: Double,
    val longitude: Double,
    /** Horizontal accuracy in metres. Null, NaN or negative counts as weak. */
    val accuracyMetres: Double?,
    /** Whether the phone says the position is mocked. Null counts as mocked. */
    val mocked: Boolean?,
)

/** Result of the position rules: the status and the distance, which is logged whenever a position was sent. */
data class LocationOutcome(
    val status: ClaimStatus,
    val distanceMetres: Double?,
)

object LocationRules {
    const val MAX_ACCURACY_METRES = 150.0
    const val MAX_ACCURACY_ALLOWANCE_METRES = 75.0

    /**
     * Position checks, in spec order: no position, mocked, weak accuracy, too far.
     * Too far means distance over `radius + min(accuracy, 75)`. Exactly on the limit passes.
     */
    fun check(
        landmarkLat: Double,
        landmarkLng: Double,
        radiusMetres: Int,
        fix: Fix?,
    ): LocationOutcome {
        if (fix == null || !Geo.isValidPosition(fix.latitude, fix.longitude)) {
            return LocationOutcome(ClaimStatus.NO_LOCATION, null)
        }
        val distance = Geo.distanceMetres(landmarkLat, landmarkLng, fix.latitude, fix.longitude)
        if (fix.mocked != false) return LocationOutcome(ClaimStatus.MOCK_LOCATION, distance)
        val accuracy = fix.accuracyMetres
        if (accuracy == null || accuracy.isNaN() || accuracy < 0 || accuracy > MAX_ACCURACY_METRES) {
            return LocationOutcome(ClaimStatus.WEAK_LOCATION, distance)
        }
        val allowed = radiusMetres + min(accuracy, MAX_ACCURACY_ALLOWANCE_METRES)
        val status = if (distance > allowed) ClaimStatus.TOO_FAR else ClaimStatus.AWARDED
        return LocationOutcome(status, distance)
    }
}

/** Whether the signature and station were good (bad format, bad signature or revoked station is [INVALID]). */
enum class QrCheck { VALID, INVALID }

/** Whether a changing code is inside the accepted age. Printed codes are always [WITHIN]. */
enum class CodeAge { WITHIN, OUTSIDE }

/** Everything the server knows when it decides one scan. */
data class ClaimInput(
    val attemptsInLastMinute: Int,
    val qr: QrCheck,
    val alreadyEarned: Boolean,
    val landmarkOpen: Boolean,
    val codeAge: CodeAge,
    val landmarkLat: Double,
    val landmarkLng: Double,
    val radiusMetres: Int,
    val fix: Fix?,
)

/**
 * The claim decision in the exact order of spec section 7. The first match wins.
 * The real decision is made by the server SQL; this is the executable form of the same table. The tests for
 * both use it, and demo mode uses it to simulate answers without a server.
 */
object ClaimRules {
    const val MAX_ATTEMPTS_PER_MINUTE = 12

    fun decide(input: ClaimInput): LocationOutcome {
        val early =
            when {
                input.attemptsInLastMinute >= MAX_ATTEMPTS_PER_MINUTE -> ClaimStatus.RATE_LIMITED
                input.qr == QrCheck.INVALID -> ClaimStatus.INVALID
                input.alreadyEarned -> ClaimStatus.ALREADY_EARNED
                !input.landmarkOpen -> ClaimStatus.CLOSED
                input.codeAge == CodeAge.OUTSIDE -> ClaimStatus.EXPIRED
                else -> null
            }
        if (early != null) return LocationOutcome(early, null)
        return LocationRules.check(input.landmarkLat, input.landmarkLng, input.radiusMetres, input.fix)
    }
}
