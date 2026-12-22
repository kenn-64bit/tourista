package ph.lakbay.medals.demo

import android.content.Context
import androidx.core.content.edit

/** Where demo data is kept between runs. */
interface DemoStore {
    fun load(): String?

    fun save(text: String)
}

class MemoryDemoStore(
    private var text: String? = null,
) : DemoStore {
    override fun load(): String? = text

    override fun save(text: String) {
        this.text = text
    }
}

/** Keeps demo data in this app's private storage. It is excluded from backups (see backup_rules.xml). */
class PrefsDemoStore(
    context: Context,
) : DemoStore {
    private val prefs = context.getSharedPreferences("lakbay_demo", Context.MODE_PRIVATE)

    override fun load(): String? = prefs.getString(KEY, null)

    override fun save(text: String) {
        prefs.edit { putString(KEY, text) }
    }

    private companion object {
        const val KEY = "state"
    }
}
