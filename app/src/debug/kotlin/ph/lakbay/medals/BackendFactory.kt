package ph.lakbay.medals

import android.content.Context
import ph.lakbay.core.api.LakbayApi
import ph.lakbay.medals.demo.DemoBackend
import ph.lakbay.medals.demo.PrefsDemoStore

/** Debug builds use the offline demo backend, so the app can be tried with no server. */
object BackendFactory {
    fun create(context: Context): LakbayApi = DemoBackend(PrefsDemoStore(context))
}
