package ph.lakbay.medals.ui.theme

import android.app.UiModeManager
import android.content.Context
import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit

/** The three choices of the Appearance screen (design section 2.5). */
enum class ThemeMode(
    val label: String,
) {
    SYSTEM("Same as phone"),
    LIGHT("Light"),
    DARK("Dark"),
}

/** The saved appearance choice. A change applies at once and survives a restart. */
class Appearance(
    private val context: Context,
) {
    private val prefs = context.getSharedPreferences("appearance", Context.MODE_PRIVATE)

    var mode by mutableStateOf(saved())
        private set

    private fun saved(): ThemeMode {
        val name = prefs.getString(KEY, null)
        return ThemeMode.entries.firstOrNull { it.name == name } ?: ThemeMode.SYSTEM
    }

    fun choose(choice: ThemeMode) {
        mode = choice
        prefs.edit { putString(KEY, choice.name) }
        // From Android 12 the system is told too, so the launch screen matches before any of our code runs.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(UiModeManager::class.java).setApplicationNightMode(
                when (choice) {
                    ThemeMode.SYSTEM -> UiModeManager.MODE_NIGHT_AUTO
                    ThemeMode.LIGHT -> UiModeManager.MODE_NIGHT_NO
                    ThemeMode.DARK -> UiModeManager.MODE_NIGHT_YES
                },
            )
        }
    }

    private companion object {
        const val KEY = "mode"
    }
}
