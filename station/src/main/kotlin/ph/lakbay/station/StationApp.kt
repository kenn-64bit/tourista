package ph.lakbay.station

import android.app.Application
import ph.lakbay.core.station.StationApi
import ph.lakbay.station.data.StationStore

/** Holds the one backend and the encrypted store the screens use. */
class StationApp : Application() {
    lateinit var api: StationApi
        private set
    lateinit var store: StationStore
        private set

    override fun onCreate() {
        super.onCreate()
        api = StationBackendFactory.create()
        store = StationStore(this)
    }
}
