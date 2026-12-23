package ph.lakbay.medals.demo

import org.junit.Assert.assertEquals
import org.junit.Test
import ph.lakbay.core.ClaimStatus
import ph.lakbay.core.LandmarkCatalogue
import ph.lakbay.core.api.ApiError
import ph.lakbay.core.api.ApiResult
import ph.lakbay.core.api.getOrNull

class DemoTestToolsTest {
    private val landmark = LandmarkCatalogue.landmarks.first().id
    private val code = DemoCodes.printedPayload(landmark)

    private fun backend() = DemoBackend(MemoryDemoStore()).apply { signInAs(admin = false) }

    private fun DemoBackend.earned() =
        catalogue()
            .getOrNull()!!
            .landmarks
            .filter { it.earned }
            .map { it.id }

    @Test
    fun aScriptedAnswerIsUsedOnce() {
        val backend = backend()
        backend.answerNextScan(ClaimStatus.EXPIRED)
        assertEquals(ClaimStatus.EXPIRED, backend.claimMedal(code, null).getOrNull()?.status)
        // Back to the real rules: with no location fix the demo still uses its pretend one, and awards.
        assertEquals(ClaimStatus.AWARDED, backend.claimMedal(code, null).getOrNull()?.status)
    }

    @Test
    fun aScriptedSuccessSavesTheMedal() {
        val backend = backend()
        backend.answerNextScan(ClaimStatus.AWARDED)
        assertEquals(landmark, backend.claimMedal(code, null).getOrNull()?.landmarkId)
        assertEquals(listOf(landmark), backend.earned())
    }

    @Test
    fun offlineFailsTheListAndTheScan() {
        val backend = backend()
        backend.network = DemoNetwork.OFFLINE
        assertEquals(ApiError.NETWORK, (backend.catalogue() as ApiResult.Failure).error)
        assertEquals(ApiError.NETWORK, (backend.claimMedal(code, null) as ApiResult.Failure).error)
    }

    @Test
    fun medalsCanBeGivenAndTaken() {
        val backend = backend()
        backend.setEarned(setOf(landmark))
        assertEquals(listOf(landmark), backend.earned())
        backend.setEarned(emptySet())
        assertEquals(emptyList<String>(), backend.earned())
    }
}
