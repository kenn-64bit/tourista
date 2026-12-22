package ph.lakbay.station

import ph.lakbay.core.LandmarkCatalogue
import ph.lakbay.core.api.ApiError
import ph.lakbay.core.api.ApiResult
import ph.lakbay.core.station.Hex
import ph.lakbay.core.station.PairedStation
import ph.lakbay.core.station.PairingCode
import ph.lakbay.core.station.StationApi
import java.security.SecureRandom
import java.util.UUID

/** Debug builds use an offline demo so the tablet can be tried with no server. */
object StationBackendFactory {
    fun create(): StationApi = DemoStationApi
}

/**
 * Demo pairing. The code "DEMO-0000" pairs with landmark 1; "DEMO-0003" pairs with landmark 3, and so on.
 * The secret is made at random on the tablet. The demo visitor app cannot check signatures, so it only
 * recognises the station id (the same formula as its own demo codes).
 */
object DemoStationApi : StationApi {
    override fun pair(code: String): ApiResult<PairedStation> {
        val clean = PairingCode.normalise(code)
        val number = clean.removePrefix(DEMO_PREFIX).takeIf { clean.startsWith(DEMO_PREFIX) }?.toIntOrNull()
        val landmark =
            LandmarkCatalogue.landmarks.firstOrNull { it.number == (if (number == 0) 1 else number) }
                ?: return ApiResult.Failure(ApiError.WRONG_CODE)
        val id = UUID.nameUUIDFromBytes("lakbay-demo-tablet-${landmark.id}".toByteArray()).toString()
        val secret = ByteArray(SECRET_BYTES).also(SecureRandom()::nextBytes)
        return ApiResult.Ok(PairedStation(id, landmark.id, landmark.name, Hex.encode(secret)))
    }

    override fun serverTimeMillis(): ApiResult<Long> = ApiResult.Ok(System.currentTimeMillis())

    private const val DEMO_PREFIX = "DEMO"
    private const val SECRET_BYTES = 32
}
