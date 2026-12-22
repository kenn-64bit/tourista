package ph.lakbay.medals.demo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ph.lakbay.core.ClaimStatus
import ph.lakbay.core.Fix
import ph.lakbay.core.Geo
import ph.lakbay.core.QrCode
import ph.lakbay.core.QrParser
import ph.lakbay.core.QrWindow
import ph.lakbay.core.api.ApiError
import ph.lakbay.core.api.ApiResult
import ph.lakbay.core.api.Catalogue
import ph.lakbay.core.api.ClaimResponse
import ph.lakbay.core.api.Clock
import ph.lakbay.core.api.Session
import ph.lakbay.core.api.SignUpOutcome
import ph.lakbay.core.api.getOrNull

class DemoBackendTest {
    private var now = 1_790_000_000_000L
    private val store = MemoryDemoStore()

    private fun backend(s: DemoStore = store) = DemoBackend(s) { now }

    private fun <T> ApiResult<T>.ok(): T = (this as ApiResult.Ok).value

    private fun ApiResult<*>.error(): ApiError = (this as ApiResult.Failure).error

    private fun DemoBackend.collector() = apply { signInAs(admin = false) }

    private fun DemoBackend.admin() = apply { signInAs(admin = true) }

    private fun DemoBackend.scan(
        payload: String,
        fix: Fix? = null,
    ): ClaimResponse = claimMedal(payload, fix).ok()

    private val sky = "sky-ranch"

    private fun printed(id: String = sky) = DemoCodes.printedPayload(id)

    private fun tablet(
        id: String = sky,
        at: Long = now,
    ) = DemoCodes.tabletPayload(id, at)

    // ------------------------------------------------------------------ accounts

    @Test
    fun demoAccountsExistAndSignIn() {
        val b = backend()
        assertNull(b.currentSession())
        assertEquals("demo@lakbay.test", b.signIn("demo@lakbay.test", "password123").ok().email)
        assertFalse(b.profile().ok().isAdmin)
        assertEquals("demo@lakbay.test", b.currentSession()?.email)
        b.signIn("  ADMIN@Lakbay.Test ", "password123")
        assertTrue(b.profile().ok().isAdmin)
    }

    @Test
    fun wrongOrUnknownCredentialsGiveTheSameError() {
        val b = backend()
        assertEquals(ApiError.INVALID_CREDENTIALS, b.signIn("demo@lakbay.test", "nope").error())
        assertEquals(ApiError.INVALID_CREDENTIALS, b.signIn("nobody@lakbay.test", "password123").error())
        assertNull(b.currentSession())
    }

    @Test
    fun signUpNeedsAnEmailCodeBeforeTheAccountWorks() {
        val b = backend()
        assertEquals(ApiError.INVALID_EMAIL, b.signUp("not an email", "password123", "A").error())
        assertEquals(ApiError.WEAK_PASSWORD, b.signUp("new@lakbay.test", "short", "A").error())
        b.signUp("new@lakbay.test", "password123", "  Newbie  ").ok()
        assertEquals(ApiError.EMAIL_NOT_CONFIRMED, b.signIn("new@lakbay.test", "password123").error())
        assertEquals(ApiError.WRONG_CODE, b.confirmEmail("new@lakbay.test", "000000").error())
        assertEquals(ApiError.WRONG_CODE, b.confirmEmail("nobody@lakbay.test", DemoBackend.CODE).error())
        assertNull(b.currentSession())
        b.confirmEmail("new@lakbay.test", " ${DemoBackend.CODE} ").ok()
        assertEquals("Newbie", b.profile().ok().displayName)
        b.signOut()
        assertNull(b.currentSession())
        b.signIn("new@lakbay.test", "password123").ok()
        assertNotNull(b.currentSession())
    }

    @Test
    fun blankNameFallsBackAndLongNamesAreCut() {
        val b = backend()
        b.signUp("a@lakbay.test", "password123", "   ").ok()
        b.confirmEmail("a@lakbay.test", DemoBackend.CODE).ok()
        assertEquals("Explorer", b.profile().ok().displayName)
        b.signUp("b@lakbay.test", "password123", "x".repeat(100)).ok()
        b.confirmEmail("b@lakbay.test", DemoBackend.CODE).ok()
        assertEquals(
            40,
            b
                .profile()
                .ok()
                .displayName.length,
        )
    }

    @Test
    fun passwordResetNeedsTheCodeAndAGoodPassword() {
        val b = backend()
        assertTrue(b.requestPasswordReset("nobody@lakbay.test") is ApiResult.Ok)
        assertEquals(ApiError.WRONG_CODE, b.resetPassword("demo@lakbay.test", "999999", "newpassword1").error())
        assertEquals(
            ApiError.WRONG_CODE,
            b.resetPassword("nobody@lakbay.test", DemoBackend.CODE, "newpassword1").error(),
        )
        assertEquals(ApiError.WEAK_PASSWORD, b.resetPassword("demo@lakbay.test", DemoBackend.CODE, "short").error())
        b.resetPassword("demo@lakbay.test", DemoBackend.CODE, "newpassword1").ok()
        assertNotNull(b.currentSession())
        b.signOut()
        assertEquals(ApiError.INVALID_CREDENTIALS, b.signIn("demo@lakbay.test", "password123").error())
        b.signIn("demo@lakbay.test", "newpassword1").ok()
    }

    @Test
    fun deletingTheAccountErasesItAndItsMedals() {
        val b = backend().collector()
        assertEquals(ClaimStatus.AWARDED, b.scan(printed()).status)
        b.deleteAccount().ok()
        assertNull(b.currentSession())
        assertEquals(ApiError.INVALID_CREDENTIALS, b.signIn("demo@lakbay.test", "password123").error())
        assertEquals(ApiError.NOT_SIGNED_IN, b.deleteAccount().error())
        assertEquals(ApiError.NOT_SIGNED_IN, b.profile().error())
        assertEquals(ApiError.NOT_SIGNED_IN, b.catalogue().error())
        assertEquals(ApiError.NOT_SIGNED_IN, b.claimMedal(printed(), null).error())
    }

    // ------------------------------------------------------------------ catalogue visibility (same rules as the server)

    private fun Catalogue.ids() = landmarks.map { it.id }

    @Test
    fun collectorSeesTenOpenLandmarksWithNoSwitchDetails() {
        val c = backend().collector().catalogue().ok()
        assertEquals(10, c.landmarks.size)
        assertEquals(1, c.regions.size)
        assertTrue(c.landmarks.all { it.open && !it.earned && it.enabled == null && it.regionEnabled == null })
        assertNull(c.regions.single().enabled)
        assertEquals((1..10).toList(), c.landmarks.map { it.sortOrder })
    }

    @Test
    fun switchedOffLandmarkIsHiddenUnlessYouHoldTheMedal() {
        val b = backend().collector()
        b.scan(printed(sky))
        b.signOut()
        b.admin().setLandmarkEnabled(sky, false).ok()
        b.setLandmarkEnabled("corregidor", false).ok()
        b.signInAs(admin = false)
        val c = b.catalogue().ok()
        assertEquals(9, c.landmarks.size)
        assertFalse("corregidor" in c.ids())
        val held = c.landmarks.single { it.id == sky }
        assertTrue(held.earned)
        assertFalse(held.open)
        assertNotNull(held.earnedAtMillis)
    }

    @Test
    fun regionOffHidesEverythingExceptHeldMedals() {
        val b = backend().collector()
        b.scan(printed(sky))
        b.admin().setRegionEnabled("cavite", false).ok()
        val admin = b.catalogue().ok()
        assertEquals(10, admin.landmarks.size)
        assertEquals(false, admin.regions.single().enabled)
        assertTrue(admin.landmarks.all { it.enabled == true && it.regionEnabled == false && !it.open })
        b.signInAs(admin = false)
        val c = b.catalogue().ok()
        assertEquals(listOf(sky), c.ids())
        assertEquals(1, c.regions.size)
        b.admin().setRegionEnabled("cavite", true).ok()
        b.signInAs(admin = false)
        assertEquals(
            10,
            b
                .catalogue()
                .ok()
                .landmarks.size,
        )
    }

    // ------------------------------------------------------------------ claims

    @Test
    fun printedSignAwardsOnceAndThenSaysAlreadyEarned() {
        val b = backend().collector()
        val first = b.scan(printed())
        assertEquals(ClaimResponse(ClaimStatus.AWARDED, sky), first)
        assertTrue(
            b
                .catalogue()
                .ok()
                .landmarks
                .single { it.id == sky }
                .earned,
        )
        assertEquals(
            now,
            b
                .catalogue()
                .ok()
                .landmarks
                .single { it.id == sky }
                .earnedAtMillis,
        )
        assertEquals(ClaimResponse(ClaimStatus.ALREADY_EARNED, sky), b.scan(printed()))
        assertEquals(ClaimResponse(ClaimStatus.ALREADY_EARNED, sky), b.scan(tablet()))
    }

    @Test
    fun medalsBelongToTheAccount() {
        val b = backend().collector()
        b.scan(printed())
        b.signOut()
        b.admin()
        assertFalse(
            b
                .catalogue()
                .ok()
                .landmarks
                .single { it.id == sky }
                .earned,
        )
        assertEquals(ClaimStatus.AWARDED, b.scan(printed()).status)
    }

    @Test
    fun changingCodeWindowsFollowTheSectionSixAges() {
        val window = QrWindow.SECONDS * 1000
        val cases =
            listOf(
                now + 2 * window to ClaimStatus.EXPIRED,
                now + window to ClaimStatus.AWARDED,
                now to ClaimStatus.AWARDED,
                now - window to ClaimStatus.AWARDED,
                now - 2 * window to ClaimStatus.AWARDED,
                now - 3 * window to ClaimStatus.EXPIRED,
                now - 60_000 to ClaimStatus.EXPIRED,
                0L to ClaimStatus.EXPIRED,
            )
        cases.forEach { (at, want) ->
            val b = backend(MemoryDemoStore()).collector()
            assertEquals("code made at $at", want, b.scan(tablet(at = at)).status)
        }
    }

    @Test
    fun badCodesAreInvalid() {
        val b = backend().collector()
        val good = printed()
        listOf(
            "",
            "hello",
            good + "x",
            good.replace("LKP1", "LKB1"),
            good.replace(DemoCodes.idFor(sky, true), DemoCodes.idFor(sky, false)),
            good.replace(DemoCodes.idFor(sky, true), "11111111-2222-3333-4444-555555555555"),
            tablet().replace("LKB1", "LKP1"),
            "https://example.com/$good",
        ).forEach { assertEquals("'$it'", ClaimStatus.INVALID, b.scan(it).status) }
        assertNull(b.scan("hello").landmarkId)
    }

    @Test
    fun demoModeDoesNotCheckSignaturesBecauseTheAppHoldsNoSecret() {
        // This is the limit of demo mode, not a feature: the SQL tests prove the real signature checks.
        val b = backend().collector()
        val edited = printed().dropLast(3) + "abc"
        assertEquals(ClaimStatus.AWARDED, b.scan(edited).status)
    }

    @Test
    fun theLocationSettingDecidesTheDistanceRules() {
        val cases =
            listOf(
                DemoLocation.AT_LANDMARK to ClaimStatus.AWARDED,
                DemoLocation.MANILA to ClaimStatus.TOO_FAR,
                DemoLocation.NONE to ClaimStatus.NO_LOCATION,
                DemoLocation.MOCKED to ClaimStatus.MOCK_LOCATION,
                DemoLocation.WEAK to ClaimStatus.WEAK_LOCATION,
                DemoLocation.DEVICE to ClaimStatus.NO_LOCATION,
            )
        cases.forEach { (location, want) ->
            val b = backend(MemoryDemoStore()).collector()
            b.setLocation(location)
            assertEquals(location.name, want, b.scan(printed()).status)
        }
    }

    @Test
    fun deviceLocationUsesTheRealFixThePhoneSends() {
        val sky =
            ph.lakbay.core.LandmarkCatalogue
                .byId(sky)!!
        val near = Fix(sky.latitude, sky.longitude, 5.0, false)
        val far = Fix(sky.latitude + 0.5, sky.longitude, 5.0, false)
        val mocked = near.copy(mocked = true)
        assertEquals(
            ClaimStatus.AWARDED,
            backend(MemoryDemoStore())
                .collector()
                .also {
                    it.setLocation(DemoLocation.DEVICE)
                }.scan(printed(), near)
                .status,
        )
        assertEquals(
            ClaimStatus.TOO_FAR,
            backend(MemoryDemoStore())
                .collector()
                .also {
                    it.setLocation(DemoLocation.DEVICE)
                }.scan(printed(), far)
                .status,
        )
        assertEquals(
            ClaimStatus.MOCK_LOCATION,
            backend(MemoryDemoStore())
                .collector()
                .also {
                    it.setLocation(DemoLocation.DEVICE)
                }.scan(printed(), mocked)
                .status,
        )
        assertTrue(Geo.distanceMetres(sky.latitude, sky.longitude, far.latitude, far.longitude) > 50_000)
    }

    @Test
    fun closedLandmarkAnswersClosedAndAHolderStillGetsAlreadyEarned() {
        val b = backend().collector()
        b.signOut()
        b.admin().setLandmarkEnabled(sky, false).ok()
        b.signInAs(admin = false)
        assertEquals(ClaimStatus.CLOSED, b.scan(printed()).status)
        b.admin().setLandmarkEnabled(sky, true).ok()
        b.signInAs(admin = false)
        assertEquals(ClaimStatus.AWARDED, b.scan(printed()).status)
        b.admin().setLandmarkEnabled(sky, false).ok()
        b.signInAs(admin = false)
        assertEquals(ClaimStatus.ALREADY_EARNED, b.scan(printed()).status)
    }

    @Test
    fun twelveTriesInAMinuteTripTheRateLimitAndTheLimitedTryIsNotCounted() {
        val b = backend().collector()
        repeat(12) { assertEquals(ClaimStatus.INVALID, b.scan("garbage $it").status) }
        assertEquals(
            12,
            b
                .snapshot()
                .attempts.values
                .single()
                .size,
        )
        assertEquals(ClaimStatus.RATE_LIMITED, b.scan(printed()).status)
        assertEquals(ClaimStatus.RATE_LIMITED, b.scan(printed()).status)
        assertEquals(
            12,
            b
                .snapshot()
                .attempts.values
                .single()
                .size,
        )
        now += 59_000
        assertEquals(ClaimStatus.RATE_LIMITED, b.scan(printed()).status)
        now += 2_000
        assertEquals(ClaimStatus.AWARDED, b.scan(printed()).status)
    }

    @Test
    fun forcedAnswerAppliesToKnownStationsAndNeverOverridesTheRateLimit() {
        ClaimStatus.entries.forEach { forced ->
            val b = backend(MemoryDemoStore()).collector()
            b.setForcedStatus(forced)
            val r = b.scan(printed())
            assertEquals(forced, r.status)
            val named = forced == ClaimStatus.AWARDED || forced == ClaimStatus.ALREADY_EARNED
            assertEquals(forced.name, if (named) sky else null, r.landmarkId)
            val earned =
                b
                    .catalogue()
                    .ok()
                    .landmarks
                    .single { it.id == sky }
                    .earned
            if (forced != ClaimStatus.RATE_LIMITED) assertEquals(forced.name, forced == ClaimStatus.AWARDED, earned)
        }
        val b = backend(MemoryDemoStore()).collector()
        b.setForcedStatus(ClaimStatus.AWARDED)
        assertEquals(ClaimStatus.INVALID, b.scan("garbage").status)
        repeat(11) { b.scan("garbage") }
        assertEquals(ClaimStatus.RATE_LIMITED, b.scan(printed()).status)
        b.setForcedStatus(null)
        now += 61_000
        assertEquals(ClaimStatus.AWARDED, b.scan(printed()).status)
    }

    @Test
    fun revokedStationsAreInvalidUntilANewOneIsCreated() {
        val b = backend().admin()
        assertEquals(2, b.revokeStations(sky).ok())
        assertEquals(0, b.revokeStations(sky).ok())
        assertEquals(ClaimStatus.INVALID, b.scan(printed()).status)
        assertEquals(ClaimStatus.AWARDED, b.scan(printed("corregidor")).status)
        b.createStation(sky, printed = true).ok()
        assertEquals(ClaimStatus.AWARDED, b.scan(printed()).status)
    }

    // ------------------------------------------------------------------ admin

    @Test
    fun onlyAdminsMayUseAdminCalls() {
        val b = backend().collector()
        listOf(
            b.setRegionEnabled("cavite", false),
            b.setLandmarkEnabled(sky, false),
            b.createStation(sky, true),
            b.revokeStations(sky),
        ).forEach { assertEquals(ApiError.FORBIDDEN, it.error()) }
        b.signOut()
        listOf(
            b.setRegionEnabled("cavite", false),
            b.setLandmarkEnabled(sky, false),
            b.createStation(sky, true),
            b.revokeStations(sky),
        ).forEach { assertEquals(ApiError.NOT_SIGNED_IN, it.error()) }
        assertEquals(
            10,
            b
                .collector()
                .catalogue()
                .ok()
                .landmarks.size,
        )
    }

    @Test
    fun adminCallsRejectUnknownIds() {
        val b = backend().admin()
        assertEquals(ApiError.NOT_FOUND, b.setRegionEnabled("nowhere", true).error())
        assertEquals(ApiError.NOT_FOUND, b.setLandmarkEnabled("nowhere", true).error())
        assertEquals(ApiError.NOT_FOUND, b.createStation("nowhere", true).error())
        assertEquals(ApiError.NOT_FOUND, b.revokeStations("nowhere").error())
    }

    @Test
    fun createStationGivesAFinishedPrintedCodeOrAPairingCode() {
        val b = backend().admin()
        val sign = b.createStation(sky, printed = true).ok()
        assertNull(sign.pairingCode)
        assertTrue(QrParser.parse(sign.printedCode!!) is QrCode.Printed)
        assertEquals(DemoCodes.idFor(sky, true), sign.stationId)
        val tabletSetup = b.createStation(sky, printed = false).ok()
        assertNull(tabletSetup.printedCode)
        assertEquals(DemoBackend.DEMO_PAIRING_CODE, tabletSetup.pairingCode)
        assertEquals(now + 24 * 3_600_000L, tabletSetup.pairingExpiresAtMillis)
        assertEquals(ClaimStatus.AWARDED, backend(MemoryDemoStore()).collector().scan(sign.printedCode!!).status)
    }

    @Test
    fun serverTimeIsTheClock() {
        assertEquals(now, backend().serverTimeMillis().ok())
    }

    // ------------------------------------------------------------------ remembering and resetting

    @Test
    fun everythingSurvivesARestart() {
        val b = backend().collector()
        b.scan(printed())
        b.setLocation(DemoLocation.MANILA)
        b.setForcedStatus(ClaimStatus.TOO_FAR)
        b.signOut()
        b.admin().setLandmarkEnabled("corregidor", false).ok()
        val again = backend()
        assertEquals("admin@lakbay.test", again.currentSession()?.email)
        assertEquals(DemoLocation.MANILA, again.snapshot().location)
        assertEquals(ClaimStatus.TOO_FAR, again.snapshot().forcedStatus)
        assertFalse(
            again
                .catalogue()
                .ok()
                .landmarks
                .single { it.id == "corregidor" }
                .enabled!!,
        )
        again.signIn("demo@lakbay.test", "password123").ok()
        assertTrue(
            again
                .catalogue()
                .ok()
                .landmarks
                .single { it.id == sky }
                .earned,
        )
        assertEquals(
            9,
            again
                .catalogue()
                .ok()
                .landmarks.size,
        )
    }

    @Test
    fun unreadableSavedDataGivesTheStartingDataNotACrash() {
        listOf(
            "",
            "garbage",
            "lakbay-demo-1\nacct|only|two",
            "lakbay-demo-1\nloc|NOWHERE",
            "lakbay-demo-1\nearned|a|b|notanumber",
            "lakbay-demo-2\nsigned|x",
        ).forEach {
            val b = backend(MemoryDemoStore(it))
            assertEquals(it, 2, b.snapshot().accounts.size)
            b.signIn("demo@lakbay.test", "password123").ok()
        }
    }

    @Test
    fun aClaimIsSavedTheMomentItHappens() {
        val b = backend().collector()
        b.scan(printed())
        // A new backend on the same store stands for the app being killed right after the scan.
        val again = backend()
        assertEquals("demo@lakbay.test", again.currentSession()?.email)
        assertTrue(
            again
                .catalogue()
                .ok()
                .landmarks
                .single { it.id == sky }
                .earned,
        )
        assertEquals(
            1,
            again
                .snapshot()
                .attempts.values
                .single()
                .size,
        )
    }

    @Test
    fun deletingTheAccountLeavesNoMedalsOrHistoryBehind() {
        val b = backend().collector()
        val id = b.currentSession()!!.userId
        b.scan(printed())
        assertTrue(b.snapshot().earned.containsKey(id))
        b.deleteAccount().ok()
        assertFalse(b.snapshot().earned.containsKey(id))
        assertFalse(b.snapshot().attempts.containsKey(id))
        assertFalse(backend().snapshot().earned.containsKey(id))
        assertTrue(backend().snapshot().accounts.none { it.userId == id })
    }

    @Test
    fun signingUpWithAnExistingEmailLooksLikeASuccessAndChangesNothing() {
        val b = backend()
        val before = b.snapshot().accounts.size
        assertEquals(SignUpOutcome.NEEDS_EMAIL_CODE, b.signUp("DEMO@lakbay.test", "otherpassword", "Mallory").ok())
        assertEquals(before, b.snapshot().accounts.size)
        // The fixed code cannot be used to walk into an account that is already confirmed.
        assertEquals(ApiError.WRONG_CODE, b.confirmEmail("demo@lakbay.test", DemoBackend.CODE).error())
        assertNull(b.currentSession())
        b.signIn("demo@lakbay.test", "password123").ok()
    }

    @Test
    fun aClaimAtALandmarkInAClosedRegionIsClosed() {
        val b = backend().admin()
        b.setRegionEnabled("cavite", false).ok()
        b.signInAs(admin = false)
        assertEquals(ClaimStatus.CLOSED, b.scan(printed()).status)
        assertFalse(
            b
                .snapshot()
                .earned.values
                .any { it.containsKey(sky) },
        )
        b.admin().setRegionEnabled("cavite", true).ok()
        b.signInAs(admin = false)
        assertEquals(ClaimStatus.AWARDED, b.scan(printed()).status)
    }

    @Test
    fun aForcedAwardNeverMovesTheDateOfAMedalYouAlreadyHave() {
        val b = backend().collector()
        b.scan(printed())
        val first =
            b
                .catalogue()
                .ok()
                .landmarks
                .single { it.id == sky }
                .earnedAtMillis
        now += 5_000
        b.setForcedStatus(ClaimStatus.AWARDED)
        assertEquals(ClaimStatus.AWARDED, b.scan(printed()).status)
        assertEquals(
            first,
            b
                .catalogue()
                .ok()
                .landmarks
                .single { it.id == sky }
                .earnedAtMillis,
        )
    }

    @Test
    fun theDemoButtonsStillWorkAfterTheDemoAccountIsDeleted() {
        val b = backend().collector()
        b.scan(printed())
        b.deleteAccount().ok()
        b.signInAs(admin = false)
        assertEquals("demo@lakbay.test", b.currentSession()?.email)
        assertFalse(
            b
                .catalogue()
                .ok()
                .landmarks
                .single { it.id == sky }
                .earned,
        )
        assertEquals(2, b.snapshot().accounts.size)
        b.admin()
        b.deleteAccount().ok()
        assertTrue(b.signInAs(admin = true).email == "admin@lakbay.test")
        assertTrue(b.profile().ok().isAdmin)
    }

    @Test
    fun theSnapshotIsACopyThatCannotChangeTheDemoData() {
        val b = backend().collector()
        val copy = b.snapshot()
        copy.earned.clear()
        copy.accounts.clear()
        b.scan(printed())
        assertEquals(2, b.snapshot().accounts.size)
        assertTrue(b.snapshot().earned.isNotEmpty())
        assertTrue(copy.earned.isEmpty())
    }

    @Test
    fun resetAllBringsBackTheStartingData() {
        val b = backend().collector()
        b.scan(printed())
        b.setForcedStatus(ClaimStatus.CLOSED)
        b.resetAll()
        assertNull(b.currentSession())
        assertNull(b.snapshot().forcedStatus)
        assertEquals(DemoLocation.AT_LANDMARK, b.snapshot().location)
        assertTrue(b.snapshot().earned.isEmpty())
        assertEquals(2, b.snapshot().accounts.size)
    }

    @Test
    fun savedTextHandlesAwkwardCharacters() {
        val b = backend()
        b.signUp("odd@lakbay.test", "pass|word\nwith%odd chars", "Ana | Bea\nCruz").ok()
        b.confirmEmail("odd@lakbay.test", DemoBackend.CODE).ok()
        val again = backend()
        again.signOut()
        again.signIn("odd@lakbay.test", "pass|word\nwith%odd chars").ok()
        assertEquals("Ana | Bea\nCruz", again.profile().ok().displayName)
        assertEquals(Session(again.currentSession()!!.userId, "odd@lakbay.test"), again.currentSession())
    }

    @Test
    fun getOrNullHelperWorksOnDemoResults() {
        assertNotNull(backend().signIn("demo@lakbay.test", "password123").getOrNull())
        assertNull(backend().signIn("demo@lakbay.test", "x").getOrNull())
    }

    @Test
    fun theClockInterfaceDrivesTheDemo() {
        val fixed = Clock { 5L }
        assertEquals(5L, DemoBackend(MemoryDemoStore(), fixed).serverTimeMillis().ok())
    }
}
