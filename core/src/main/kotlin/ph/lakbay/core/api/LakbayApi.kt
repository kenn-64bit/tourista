package ph.lakbay.core.api

import ph.lakbay.core.ClaimStatus
import ph.lakbay.core.Fix

/** Why a call did not work. The screens turn each of these into a plain sentence. */
enum class ApiError {
    NOT_SIGNED_IN,
    FORBIDDEN,
    NOT_FOUND,
    INVALID_CREDENTIALS,
    EMAIL_NOT_CONFIRMED,
    EMAIL_TAKEN,
    INVALID_EMAIL,
    WEAK_PASSWORD,
    WRONG_CODE,
    NETWORK,
    NOT_CONFIGURED,
    UNKNOWN,
}

sealed interface ApiResult<out T> {
    data class Ok<T>(
        val value: T,
    ) : ApiResult<T>

    data class Failure(
        val error: ApiError,
    ) : ApiResult<Nothing>
}

fun <T> ApiResult<T>.getOrNull(): T? = (this as? ApiResult.Ok)?.value

data class Session(
    val userId: String,
    val email: String,
)

data class Profile(
    val id: String,
    val displayName: String,
    val isAdmin: Boolean,
)

/** What happened after sign-up. The email code is needed before the account can be used. */
enum class SignUpOutcome { NEEDS_EMAIL_CODE, }

data class CatalogueRegion(
    val id: String,
    val name: String,
    /** Only admins are told the switch value. */
    val enabled: Boolean?,
)

/** One landmark as the signed-in person may see it (the server's `catalogue()`, spec section 9). */
data class CatalogueLandmark(
    val id: String,
    val regionId: String,
    val name: String,
    val town: String,
    val description: String,
    val latitude: Double,
    val longitude: Double,
    val radiusMetres: Int,
    val sortOrder: Int,
    /** Open means the landmark and its region are both on. */
    val open: Boolean,
    val earned: Boolean,
    val earnedAtMillis: Long?,
    /** Raw switches, for admins only. */
    val enabled: Boolean?,
    val regionEnabled: Boolean?,
)

data class Catalogue(
    val regions: List<CatalogueRegion>,
    val landmarks: List<CatalogueLandmark>,
)

/** The server's answer to a scan. The landmark is named only for `awarded` and `already_earned`. */
data class ClaimResponse(
    val status: ClaimStatus,
    val landmarkId: String?,
)

/** What an admin gets back from "Set up QR". A printed sign returns the finished code, never a secret. */
data class StationSetup(
    val stationId: String,
    val landmarkId: String,
    val printedCode: String?,
    val pairingCode: String?,
    val pairingExpiresAtMillis: Long?,
)

/**
 * Everything the visitor app asks of the server. Calls block, so callers run them off the main thread.
 * Real implementation: Supabase (spec section 9). Debug builds can use the offline demo implementation.
 * No call may throw: every failure, including a lost connection, comes back as [ApiResult.Failure] (or null for
 * [currentSession]), because the screens do not catch exceptions.
 */
interface LakbayApi {
    fun currentSession(): Session?

    fun signUp(
        email: String,
        password: String,
        displayName: String,
    ): ApiResult<SignUpOutcome>

    fun confirmEmail(
        email: String,
        code: String,
    ): ApiResult<Session>

    fun signIn(
        email: String,
        password: String,
    ): ApiResult<Session>

    fun requestPasswordReset(email: String): ApiResult<Unit>

    fun resetPassword(
        email: String,
        code: String,
        newPassword: String,
    ): ApiResult<Session>

    fun signOut()

    fun deleteAccount(): ApiResult<Unit>

    fun profile(): ApiResult<Profile>

    fun catalogue(): ApiResult<Catalogue>

    /** The phone sends what it scanned and where it is. The server decides. */
    fun claimMedal(
        payload: String,
        fix: Fix?,
    ): ApiResult<ClaimResponse>

    fun setRegionEnabled(
        regionId: String,
        on: Boolean,
    ): ApiResult<Unit>

    fun setLandmarkEnabled(
        landmarkId: String,
        on: Boolean,
    ): ApiResult<Unit>

    fun createStation(
        landmarkId: String,
        printed: Boolean,
    ): ApiResult<StationSetup>

    fun revokeStations(landmarkId: String): ApiResult<Int>

    fun serverTimeMillis(): ApiResult<Long>
}
