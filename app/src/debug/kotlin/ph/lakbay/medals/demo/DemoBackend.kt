package ph.lakbay.medals.demo

import ph.lakbay.core.ClaimInput
import ph.lakbay.core.ClaimRules
import ph.lakbay.core.ClaimStatus
import ph.lakbay.core.CodeAge
import ph.lakbay.core.Fix
import ph.lakbay.core.LandmarkCatalogue
import ph.lakbay.core.QrCheck
import ph.lakbay.core.QrCode
import ph.lakbay.core.QrParser
import ph.lakbay.core.QrWindow
import ph.lakbay.core.api.ApiError
import ph.lakbay.core.api.ApiResult
import ph.lakbay.core.api.Catalogue
import ph.lakbay.core.api.CatalogueLandmark
import ph.lakbay.core.api.CatalogueRegion
import ph.lakbay.core.api.ClaimResponse
import ph.lakbay.core.api.Clock
import ph.lakbay.core.api.Credentials
import ph.lakbay.core.api.LakbayApi
import ph.lakbay.core.api.Profile
import ph.lakbay.core.api.Session
import ph.lakbay.core.api.SignUpOutcome
import ph.lakbay.core.api.StationSetup
import java.util.UUID

/** The connection the demo pretends to have. */
enum class DemoNetwork { NORMAL, SLOW, OFFLINE }

private class NextScan(
    val status: ClaimStatus?,
)

/**
 * Debug-only stand-in for the server, so the app can be tried with no account and no network.
 *
 * It applies the real rules from `core` (order of spec section 7, distance, accuracy, rate limit, switches, one
 * medal each) but it CANNOT check signatures: the visitor app has no station secret. It recognises the demo
 * station ids in [DemoCodes] instead. The SQL tests prove the real signature checks.
 *
 * Emails and password resets use the fixed code [CODE], and the demo accounts are listed in [DemoState.fresh].
 *
 * Known differences from the real server (so the demo is not mistaken for proof):
 *  - Demo stations exist for every landmark from the start. The server only accepts a station an admin created.
 *  - Signatures are not checked (see above).
 *  - The fixed code works for any account's password reset, because no email is sent.
 *  - Forced answers can award closed or revoked landmarks on purpose.
 *  - After a revoke, "Set up QR" brings the old demo station back; the server would issue a new one.
 */
class DemoBackend(
    private val store: DemoStore,
    private val clock: Clock = Clock.System,
) : LakbayApi {
    private var state: DemoState = store.load()?.let { DemoState.deserialize(it) } ?: DemoState.fresh()

    private fun save() = store.save(state.serialize())

    /** How the pretend server behaves. Not saved: a restart goes back to normal. */
    @Volatile
    var network = DemoNetwork.NORMAL

    private var nextScan: NextScan? = null

    /** Waits or fails the way a poor connection would. Never called while holding the lock. */
    private fun connect(): ApiResult.Failure? {
        val now = network
        if (now == DemoNetwork.SLOW) Thread.sleep(SLOW_MS)
        return if (now == DemoNetwork.OFFLINE) ApiResult.Failure(ApiError.NETWORK) else null
    }

    /** Fixes the answer to the next scan only. A null [status] means the connection drops. */
    @Synchronized
    fun answerNextScan(status: ClaimStatus?) {
        nextScan = NextScan(status)
    }

    /** Gives the signed-in account exactly these medals. */
    @Synchronized
    fun setEarned(landmarkIds: Set<String>) {
        val me = state.signedInUserId ?: return
        val before = state.earned[me].orEmpty()
        val now = clock.nowMillis()
        state.earned[me] = landmarkIds.associateWith { before[it] ?: now }.toMutableMap()
        save()
    }

    // ------------------------------------------------------------------ demo controls (not part of LakbayApi)

    /** A copy, so the screen can read it while a scan changes the real data on another thread. */
    @Synchronized
    fun snapshot(): DemoState = DemoState.deserialize(state.serialize())

    @Synchronized
    fun setLocation(location: DemoLocation) {
        state.location = location
        save()
    }

    /** Makes every scan end with this answer (if the code names a known station). Null means use the real rules. */
    @Synchronized
    fun setForcedStatus(status: ClaimStatus?) {
        state.forcedStatus = status
        save()
    }

    @Synchronized
    fun resetAll() {
        state = DemoState.fresh()
        save()
    }

    @Synchronized
    fun signInAs(admin: Boolean): Session {
        // A deleted demo account comes back (empty) so these buttons always work.
        val seed = DemoState.fresh().accounts.first { it.admin == admin }
        val account = state.accounts.firstOrNull { it.userId == seed.userId } ?: seed.also { state.accounts += it }
        state.signedInUserId = account.userId
        save()
        return Session(account.userId, account.email)
    }

    // ------------------------------------------------------------------ accounts

    private fun account(userId: String?) = state.accounts.firstOrNull { it.userId == userId }

    private fun byEmail(email: String) = state.accounts.firstOrNull { it.email == Credentials.normaliseEmail(email) }

    @Synchronized
    override fun currentSession(): Session? = account(state.signedInUserId)?.let { Session(it.userId, it.email) }

    @Synchronized
    override fun signUp(
        email: String,
        password: String,
        displayName: String,
    ): ApiResult<SignUpOutcome> {
        if (!Credentials.isPlausibleEmail(email)) return ApiResult.Failure(ApiError.INVALID_EMAIL)
        if (!Credentials.isAcceptablePassword(password)) return ApiResult.Failure(ApiError.WEAK_PASSWORD)
        // Like Supabase, an email that already has an account looks the same as a new one: no error, and nothing
        // is created. (The person simply never receives a usable code.)
        if (byEmail(email) != null) return ApiResult.Ok(SignUpOutcome.NEEDS_EMAIL_CODE)
        val name = displayName.trim().take(MAX_NAME).ifBlank { "Explorer" }
        state.accounts +=
            DemoAccount(UUID.randomUUID().toString(), Credentials.normaliseEmail(email), password, name, false, false)
        save()
        return ApiResult.Ok(SignUpOutcome.NEEDS_EMAIL_CODE)
    }

    @Synchronized
    override fun confirmEmail(
        email: String,
        code: String,
    ): ApiResult<Session> {
        val account = byEmail(email)
        // Only an account still waiting for its sign-up code can be confirmed this way.
        if (account == null || account.confirmed || code.trim() != CODE) return ApiResult.Failure(ApiError.WRONG_CODE)
        account.confirmed = true
        state.signedInUserId = account.userId
        save()
        return ApiResult.Ok(Session(account.userId, account.email))
    }

    @Synchronized
    override fun signIn(
        email: String,
        password: String,
    ): ApiResult<Session> {
        val account = byEmail(email)
        if (account == null || account.password != password) return ApiResult.Failure(ApiError.INVALID_CREDENTIALS)
        if (!account.confirmed) return ApiResult.Failure(ApiError.EMAIL_NOT_CONFIRMED)
        state.signedInUserId = account.userId
        save()
        return ApiResult.Ok(Session(account.userId, account.email))
    }

    /** Always succeeds, so it does not reveal which emails have accounts. */
    @Synchronized
    override fun requestPasswordReset(email: String): ApiResult<Unit> = ApiResult.Ok(Unit)

    @Synchronized
    override fun resetPassword(
        email: String,
        code: String,
        newPassword: String,
    ): ApiResult<Session> {
        val account = byEmail(email)
        if (account == null || code.trim() != CODE) return ApiResult.Failure(ApiError.WRONG_CODE)
        if (!Credentials.isAcceptablePassword(newPassword)) return ApiResult.Failure(ApiError.WEAK_PASSWORD)
        account.password = newPassword
        account.confirmed = true
        state.signedInUserId = account.userId
        save()
        return ApiResult.Ok(Session(account.userId, account.email))
    }

    @Synchronized
    override fun signOut() {
        state.signedInUserId = null
        save()
    }

    @Synchronized
    override fun deleteAccount(): ApiResult<Unit> {
        val me = account(state.signedInUserId) ?: return ApiResult.Failure(ApiError.NOT_SIGNED_IN)
        state.accounts.remove(me)
        state.earned.remove(me.userId)
        state.attempts.remove(me.userId)
        state.signedInUserId = null
        save()
        return ApiResult.Ok(Unit)
    }

    @Synchronized
    override fun profile(): ApiResult<Profile> {
        val me = account(state.signedInUserId) ?: return ApiResult.Failure(ApiError.NOT_SIGNED_IN)
        return ApiResult.Ok(Profile(me.userId, me.displayName, me.admin))
    }

    // ------------------------------------------------------------------ catalogue

    private fun landmarkOn(id: String) = state.landmarkEnabled[id] ?: true

    private fun regionOn(id: String) = state.regionEnabled[id] ?: true

    /** The same visibility rules as the server: open landmarks plus any whose medal you hold; admins see all. */
    override fun catalogue(): ApiResult<Catalogue> = connect() ?: readCatalogue()

    @Synchronized
    private fun readCatalogue(): ApiResult<Catalogue> {
        val me = account(state.signedInUserId) ?: return ApiResult.Failure(ApiError.NOT_SIGNED_IN)
        val mine = state.earned[me.userId].orEmpty()
        val landmarks =
            LandmarkCatalogue.landmarks.mapNotNull { l ->
                val open = landmarkOn(l.id) && regionOn(l.regionId)
                val at = mine[l.id]
                if (!me.admin && !open && at == null) return@mapNotNull null
                CatalogueLandmark(
                    id = l.id,
                    regionId = l.regionId,
                    name = l.name,
                    town = l.town,
                    description = l.description,
                    latitude = l.latitude,
                    longitude = l.longitude,
                    radiusMetres = l.radiusMetres,
                    sortOrder = l.number,
                    open = open,
                    earned = at != null,
                    earnedAtMillis = at,
                    enabled = if (me.admin) landmarkOn(l.id) else null,
                    regionEnabled = if (me.admin) regionOn(l.regionId) else null,
                )
            }
        val regions =
            LandmarkCatalogue.regions
                .filter { r -> me.admin || landmarks.any { it.regionId == r.id } }
                .map { CatalogueRegion(it.id, it.name, if (me.admin) regionOn(it.id) else null) }
        return ApiResult.Ok(Catalogue(regions, landmarks))
    }

    // ------------------------------------------------------------------ claims

    private fun simulatedFix(
        landmarkLat: Double,
        landmarkLng: Double,
        deviceFix: Fix?,
    ): Fix? {
        val near =
            Fix(
                landmarkLat + Math.toDegrees(NEAR_METRES / ph.lakbay.core.Geo.EARTH_RADIUS_METRES),
                landmarkLng,
                5.0,
                false,
            )
        return when (state.location) {
            DemoLocation.AT_LANDMARK -> near
            DemoLocation.DEVICE -> deviceFix
            DemoLocation.MANILA -> Fix(MANILA_LAT, MANILA_LNG, 8.0, false)
            DemoLocation.NONE -> null
            DemoLocation.MOCKED -> near.copy(mocked = true)
            DemoLocation.WEAK -> near.copy(accuracyMetres = 500.0)
        }
    }

    override fun claimMedal(
        payload: String,
        fix: Fix?,
    ): ApiResult<ClaimResponse> = connect() ?: scriptedClaim(payload) ?: decideClaim(payload, fix)

    /** The one-time answer, if one was set. It skips the rules and the rate limit. */
    @Synchronized
    private fun scriptedClaim(payload: String): ApiResult<ClaimResponse>? {
        val next = nextScan ?: return null
        val me = account(state.signedInUserId) ?: return null
        nextScan = null
        val status = next.status ?: return ApiResult.Failure(ApiError.NETWORK)
        val landmarkId = QrParser.parse(payload)?.let { DemoCodes.station(it.stationId)?.landmarkId }
        if (status == ClaimStatus.AWARDED && landmarkId != null) {
            state.earned.getOrPut(me.userId) { mutableMapOf() }.putIfAbsent(landmarkId, clock.nowMillis())
            save()
        }
        val named = status == ClaimStatus.AWARDED || status == ClaimStatus.ALREADY_EARNED
        return ApiResult.Ok(ClaimResponse(status, if (named) landmarkId else null))
    }

    @Synchronized
    private fun decideClaim(
        payload: String,
        fix: Fix?,
    ): ApiResult<ClaimResponse> {
        val me = account(state.signedInUserId) ?: return ApiResult.Failure(ApiError.NOT_SIGNED_IN)
        val now = clock.nowMillis()
        val recent = state.attempts[me.userId].orEmpty().filter { it > now - MINUTE_MS }
        state.attempts[me.userId] = recent.toMutableList()

        val code = QrParser.parse(payload)
        val station = code?.let { DemoCodes.station(it.stationId) }
        val usable =
            code != null && station != null && station.printed == (code is QrCode.Printed) &&
                station.landmarkId !in state.revokedLandmarks
        val landmark = if (usable) LandmarkCatalogue.byId(station!!.landmarkId) else null
        val age =
            when {
                code is QrCode.Changing && !QrWindow.isAccepted(QrWindow.of(now), code.window) -> CodeAge.OUTSIDE
                else -> CodeAge.WITHIN
            }
        val earnedHere = landmark != null && state.earned[me.userId].orEmpty().containsKey(landmark.id)
        val open = landmark != null && landmarkOn(landmark.id) && regionOn(landmark.regionId)
        val lat = landmark?.latitude ?: 0.0
        val lng = landmark?.longitude ?: 0.0
        val natural =
            ClaimRules
                .decide(
                    ClaimInput(
                        attemptsInLastMinute = recent.size,
                        qr = if (usable) QrCheck.VALID else QrCheck.INVALID,
                        alreadyEarned = earnedHere,
                        landmarkOpen = open,
                        codeAge = age,
                        landmarkLat = lat,
                        landmarkLng = lng,
                        radiusMetres = landmark?.radiusMetres ?: 1,
                        fix = if (landmark != null) simulatedFix(lat, lng, fix) else fix,
                    ),
                ).status
        val forced = state.forcedStatus
        val status = if (forced != null && landmark != null && natural != ClaimStatus.RATE_LIMITED) forced else natural

        if (status != ClaimStatus.RATE_LIMITED) {
            state.attempts.getOrPut(me.userId) { mutableListOf() } += now
        }
        if (status == ClaimStatus.AWARDED && landmark != null) {
            state.earned.getOrPut(me.userId) { mutableMapOf() }.putIfAbsent(landmark.id, now)
        }
        save()
        val named = status == ClaimStatus.AWARDED || status == ClaimStatus.ALREADY_EARNED
        return ApiResult.Ok(ClaimResponse(status, if (named) landmark?.id else null))
    }

    // ------------------------------------------------------------------ admin

    private fun requireAdmin(): ApiResult.Failure? {
        val me = account(state.signedInUserId) ?: return ApiResult.Failure(ApiError.NOT_SIGNED_IN)
        return if (me.admin) null else ApiResult.Failure(ApiError.FORBIDDEN)
    }

    @Synchronized
    override fun setRegionEnabled(
        regionId: String,
        on: Boolean,
    ): ApiResult<Unit> {
        requireAdmin()?.let { return it }
        if (LandmarkCatalogue.regions.none { it.id == regionId }) return ApiResult.Failure(ApiError.NOT_FOUND)
        state.regionEnabled[regionId] = on
        save()
        return ApiResult.Ok(Unit)
    }

    @Synchronized
    override fun setLandmarkEnabled(
        landmarkId: String,
        on: Boolean,
    ): ApiResult<Unit> {
        requireAdmin()?.let { return it }
        if (LandmarkCatalogue.byId(landmarkId) == null) return ApiResult.Failure(ApiError.NOT_FOUND)
        state.landmarkEnabled[landmarkId] = on
        save()
        return ApiResult.Ok(Unit)
    }

    @Synchronized
    override fun createStation(
        landmarkId: String,
        printed: Boolean,
    ): ApiResult<StationSetup> {
        requireAdmin()?.let { return it }
        if (LandmarkCatalogue.byId(landmarkId) == null) return ApiResult.Failure(ApiError.NOT_FOUND)
        state.revokedLandmarks.remove(landmarkId)
        save()
        val id = DemoCodes.idFor(landmarkId, printed)
        return ApiResult.Ok(
            if (printed) {
                StationSetup(id, landmarkId, DemoCodes.printedPayload(landmarkId), null, null)
            } else {
                StationSetup(id, landmarkId, null, DEMO_PAIRING_CODE, clock.nowMillis() + DAY_MS)
            },
        )
    }

    @Synchronized
    override fun revokeStations(landmarkId: String): ApiResult<Int> {
        requireAdmin()?.let { return it }
        if (LandmarkCatalogue.byId(landmarkId) == null) return ApiResult.Failure(ApiError.NOT_FOUND)
        val newly = state.revokedLandmarks.add(landmarkId)
        save()
        return ApiResult.Ok(if (newly) 2 else 0)
    }

    @Synchronized
    override fun serverTimeMillis(): ApiResult<Long> = ApiResult.Ok(clock.nowMillis())

    companion object {
        /** The code any demo email or password-reset step accepts. */
        const val CODE = "123456"
        const val DEMO_PAIRING_CODE = "DEMO-0000"
        private const val SLOW_MS = 4_000L
        private const val MAX_NAME = 40
        private const val NEAR_METRES = 10.0
        private const val MANILA_LAT = 14.5995
        private const val MANILA_LNG = 120.9842
        private const val MINUTE_MS = 60_000L
        private const val DAY_MS = 24 * 60 * MINUTE_MS
    }
}
