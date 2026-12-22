package ph.lakbay.station

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import ph.lakbay.station.ui.StationRoot
import ph.lakbay.station.ui.theme.StationTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // No screenshots or screen recording; the screen stays on at full brightness (spec section 8).
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE or WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.attributes =
            window.attributes.apply { screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_FULL }
        val app = application as StationApp
        setContent {
            StationTheme {
                StationRoot(app.api, app.store)
            }
        }
    }
}
