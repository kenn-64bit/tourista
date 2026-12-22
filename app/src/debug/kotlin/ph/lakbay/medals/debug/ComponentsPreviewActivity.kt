package ph.lakbay.medals.debug

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ph.lakbay.core.MedalShape
import ph.lakbay.medals.ui.components.ButtonKind
import ph.lakbay.medals.ui.components.LakbayButton
import ph.lakbay.medals.ui.components.LakbayNavBar
import ph.lakbay.medals.ui.components.LakbayTextField
import ph.lakbay.medals.ui.components.LinkButton
import ph.lakbay.medals.ui.components.NavItem
import ph.lakbay.medals.ui.components.ProgressMarkers
import ph.lakbay.medals.ui.components.SheetSurface
import ph.lakbay.medals.ui.components.Toast
import ph.lakbay.medals.ui.components.ToastHost
import ph.lakbay.medals.ui.components.ToastKind
import ph.lakbay.medals.ui.components.ToastState
import ph.lakbay.medals.ui.theme.LakbayTheme

/** Debug-only test screen for the shared parts of the design. */
class ComponentsPreviewActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { LakbayTheme { ComponentsPreview() } }
    }
}

@Composable
private fun ComponentsPreview() {
    var nav by remember { mutableStateOf(NavItem.MAP) }
    var text by remember { mutableStateOf("demo@lakbay") }
    val toasts =
        remember { ToastState().apply { show(Toast(ToastKind.ERROR, "Your photo didn’t upload", "Try again")) } }
    Column(Modifier.fillMaxSize().background(LakbayTheme.colors.background).statusBarsPadding()) {
        Box(Modifier.weight(1f)) {
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                val wide = Modifier.fillMaxWidth()
                LakbayButton("Scan QR code", {}, wide, icon = "scan-qr")
                LakbayButton("Directions", {}, wide, kind = ButtonKind.SECOND)
                LakbayButton("Neutral", {}, wide, kind = ButtonKind.NEUTRAL)
                LakbayButton("Delete account", {}, wide, kind = ButtonKind.DELETE)
                LakbayButton("Sign up", {}, wide, ready = false)
                LakbayButton("Signing in", {}, wide, loading = true)
                Row(verticalAlignment = Alignment.CenterVertically) { LinkButton("Reset password", {}) }
                LakbayTextField("Name", "Ana", {})
                LakbayTextField(
                    "Email",
                    text,
                    { text = it },
                    error = "Finish the address after the @, like name@email.com",
                )
                ProgressMarkers(List(10) { if (it % 2 == 0) MedalShape.HEXAGON else MedalShape.ROUND }, 3)
                SheetSurface { LakbayButton("On a sheet", {}, wide) }
            }
            ToastHost(toasts, Modifier.align(Alignment.BottomCenter))
        }
        LakbayNavBar(nav, { nav = it })
    }
}
