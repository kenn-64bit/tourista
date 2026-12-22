package ph.lakbay.station

import ph.lakbay.core.api.ApiError
import ph.lakbay.core.api.ApiResult
import ph.lakbay.core.station.PairedStation
import ph.lakbay.core.station.StationApi

/** Release builds never contain demo mode. Until the Supabase client is added they have no backend at all. */
object StationBackendFactory {
    fun create(): StationApi = Unconfigured

    private object Unconfigured : StationApi {
        override fun pair(code: String): ApiResult<PairedStation> = ApiResult.Failure(ApiError.NOT_CONFIGURED)

        override fun serverTimeMillis(): ApiResult<Long> = ApiResult.Failure(ApiError.NOT_CONFIGURED)
    }
}
