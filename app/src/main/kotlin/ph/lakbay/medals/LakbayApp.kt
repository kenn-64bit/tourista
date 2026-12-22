package ph.lakbay.medals

import android.app.Application
import ph.lakbay.core.api.LakbayApi
import ph.lakbay.medals.ui.theme.Appearance

/** Holds the appearance choice and the one backend the screens talk to. Which one it is depends on the build: see [BackendFactory]. */
class LakbayApp : Application() {
    lateinit var backend: LakbayApi
        private set

    lateinit var appearance: Appearance
        private set

    override fun onCreate() {
        super.onCreate()
        appearance = Appearance(this)
        backend = BackendFactory.create(this)
    }
}
