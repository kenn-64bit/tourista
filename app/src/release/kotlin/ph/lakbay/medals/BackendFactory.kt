package ph.lakbay.medals

import android.content.Context
import ph.lakbay.core.api.LakbayApi
import ph.lakbay.medals.data.UnconfiguredApi

/** Release builds never contain demo mode. Until the Supabase client is added they have no backend at all. */
object BackendFactory {
    fun create(context: Context): LakbayApi = UnconfiguredApi
}
