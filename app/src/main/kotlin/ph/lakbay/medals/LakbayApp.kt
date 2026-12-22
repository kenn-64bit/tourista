package ph.lakbay.medals

import android.app.Application
import ph.lakbay.core.api.LakbayApi

/** Holds the one backend the screens talk to. Which one it is depends on the build: see [BackendFactory]. */
class LakbayApp : Application() {
    lateinit var backend: LakbayApi
        private set

    override fun onCreate() {
        super.onCreate()
        backend = BackendFactory.create(this)
    }
}
