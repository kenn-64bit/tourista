package ph.lakbay.medals.data

import ph.lakbay.core.Fix
import ph.lakbay.core.api.ApiError
import ph.lakbay.core.api.ApiResult
import ph.lakbay.core.api.Catalogue
import ph.lakbay.core.api.ClaimResponse
import ph.lakbay.core.api.LakbayApi
import ph.lakbay.core.api.Profile
import ph.lakbay.core.api.Session
import ph.lakbay.core.api.SignUpOutcome
import ph.lakbay.core.api.StationSetup

/**
 * Stands in until the Supabase client is added. Every call fails with NOT_CONFIGURED, so a build with no server
 * can never pretend to award anything.
 */
object UnconfiguredApi : LakbayApi {
    private val failure = ApiResult.Failure(ApiError.NOT_CONFIGURED)

    override fun currentSession(): Session? = null

    override fun signUp(
        email: String,
        password: String,
        displayName: String,
    ): ApiResult<SignUpOutcome> = failure

    override fun confirmEmail(
        email: String,
        code: String,
    ): ApiResult<Session> = failure

    override fun signIn(
        email: String,
        password: String,
    ): ApiResult<Session> = failure

    override fun requestPasswordReset(email: String): ApiResult<Unit> = failure

    override fun resetPassword(
        email: String,
        code: String,
        newPassword: String,
    ): ApiResult<Session> = failure

    override fun signOut() = Unit

    override fun deleteAccount(): ApiResult<Unit> = failure

    override fun profile(): ApiResult<Profile> = failure

    override fun catalogue(): ApiResult<Catalogue> = failure

    override fun claimMedal(
        payload: String,
        fix: Fix?,
    ): ApiResult<ClaimResponse> = failure

    override fun setRegionEnabled(
        regionId: String,
        on: Boolean,
    ): ApiResult<Unit> = failure

    override fun setLandmarkEnabled(
        landmarkId: String,
        on: Boolean,
    ): ApiResult<Unit> = failure

    override fun createStation(
        landmarkId: String,
        printed: Boolean,
    ): ApiResult<StationSetup> = failure

    override fun revokeStations(landmarkId: String): ApiResult<Int> = failure

    override fun serverTimeMillis(): ApiResult<Long> = failure
}
