package ph.lakbay.medals.demo

import ph.lakbay.core.LandmarkCatalogue
import ph.lakbay.core.QrWindow
import java.util.UUID

/** One of the demo stations: a tablet or a printed sign at a landmark. */
data class DemoStation(
    val stationId: String,
    val landmarkId: String,
    val printed: Boolean,
)

/**
 * Demo QR codes. They look like real codes but carry a placeholder signature: the visitor app holds no station
 * secret, so demo mode cannot check signatures. It only recognises these station ids. A real server refuses them.
 */
object DemoCodes {
    /** A well-formed 22-character signature that is not a real one. */
    const val PLACEHOLDER_SIGNATURE = "DemoDemoDemoDemoDemoDe"

    private val stations: List<DemoStation> =
        LandmarkCatalogue.landmarks.flatMap { l ->
            listOf(true, false).map { printed -> DemoStation(idFor(l.id, printed), l.id, printed) }
        }

    private val byId = stations.associateBy { it.stationId }

    fun idFor(
        landmarkId: String,
        printed: Boolean,
    ): String {
        val kind = if (printed) "sign" else "tablet"
        return UUID.nameUUIDFromBytes("lakbay-demo-$kind-$landmarkId".toByteArray()).toString()
    }

    fun station(stationId: String): DemoStation? = byId[stationId]

    fun printedPayload(landmarkId: String): String = "LKP1.${idFor(landmarkId, true)}.$PLACEHOLDER_SIGNATURE"

    fun tabletPayload(
        landmarkId: String,
        timeMillis: Long,
    ): String = "LKB1.${idFor(landmarkId, false)}.${QrWindow.of(timeMillis)}.$PLACEHOLDER_SIGNATURE"
}
