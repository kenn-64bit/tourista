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
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import ph.lakbay.core.LandmarkCatalogue
import ph.lakbay.core.MedalShape
import ph.lakbay.core.api.CatalogueLandmark
import ph.lakbay.core.gallery.MedalEntry
import ph.lakbay.medals.ui.MedalImage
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
import ph.lakbay.medals.ui.map.MapLoading
import ph.lakbay.medals.ui.medals.MedalsFailed
import ph.lakbay.medals.ui.medals.MedalsLoading
import ph.lakbay.medals.ui.reveal.MedalRevealScreen
import ph.lakbay.medals.ui.reveal.RevealFacts
import ph.lakbay.medals.ui.scan.ScanBlocked
import ph.lakbay.medals.ui.scan.ScanHeader
import ph.lakbay.medals.ui.scan.ScanSheet
import ph.lakbay.medals.ui.scan.ScanWindow
import ph.lakbay.medals.ui.theme.FixedColors
import ph.lakbay.medals.ui.theme.LakbayTheme

/**
 * Debug-only test screen for the shared parts of the design. Start it with `--es screen reveal`, `checking`,
 * `refused`, `blocked`, `mapLoading`, `medalsLoading`, `medalsFailed` or `missing` to see those states, which need a real marker or a refused permission in the app.
 */
class ComponentsPreviewActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val screen = intent.getStringExtra("screen")
        setContent {
            LakbayTheme {
                when (screen) {
                    "reveal" -> RevealPreview()
                    "medalsLoading" -> InShell { MedalsLoading(0) {} }
                    "medalsFailed" -> InShell { MedalsFailed(DROPPED, {}) {} }
                    "mapLoading" -> InShell { MapLoading() }
                    "missing" -> InShell { MissingPreview() }
                    "checking", "refused", "blocked" -> ScanPreview(screen)
                    else -> ComponentsPreview()
                }
            }
        }
    }
}

private const val DROPPED = "The connection dropped. Medals you’ve earned are saved to your account."

@Composable
private fun InShell(content: @Composable () -> Unit) {
    Column(Modifier.fillMaxSize().background(LakbayTheme.colors.background)) {
        Box(Modifier.weight(1f).statusBarsPadding()) { content() }
        LakbayNavBar(NavItem.MEDALS, {})
    }
}

@Composable
private fun MissingPreview() {
    Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // A landmark with a file that is not there cannot be made from outside, so an unknown id stands in.
        MedalImage("no-such-landmark", Modifier.size(width = 121.dp, height = 134.dp))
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

@Composable
private fun RevealPreview() {
    val mark = LandmarkCatalogue.byId("sky-ranch") ?: return
    val server =
        CatalogueLandmark(
            id = mark.id,
            regionId = mark.regionId,
            name = mark.name,
            town = mark.town,
            description = mark.description,
            latitude = mark.latitude,
            longitude = mark.longitude,
            radiusMetres = mark.radiusMetres,
            sortOrder = mark.number,
            open = true,
            earned = true,
            earnedAtMillis = null,
            enabled = null,
            regionEnabled = null,
        )
    val shapes = LandmarkCatalogue.landmarks.map { it.shape }
    Box(Modifier.fillMaxSize().background(LakbayTheme.colors.background)) {
        MedalRevealScreen(
            RevealFacts(MedalEntry(mark, server), shapes, 3, "Preview Person", "Received today"),
            onClose = {},
            onViewCase = {},
        )
    }
}

@Composable
private fun ScanPreview(screen: String) {
    if (screen == "blocked") {
        Box(Modifier.fillMaxSize().background(LakbayTheme.colors.background)) {
            ScanBlocked("Lakbay can’t use your camera", "Turn on Camera in your phone settings.", {}, {})
        }
        return
    }
    Box(Modifier.fillMaxSize().background(FixedColors.scanner)) {
        val side = with(LocalDensity.current) { 240.dp.toPx() }
        val left = with(LocalDensity.current) { 75.dp.toPx() }
        ScanWindow(left, with(LocalDensity.current) { 218.dp.toPx() }, side)
        ScanHeader(
            if (screen ==
                "checking"
            ) {
                "Code found"
            } else {
                "Point the camera at the code on the marker"
            },
            false,
            {},
            {},
        )
        val checking = screen == "checking"
        ScanSheet(
            icon = if (checking) null else "error-circle",
            title = if (checking) "Checking your code" else "This isn’t a Lakbay code",
            body =
                if (checking) {
                    "This can take up to 10 seconds on a weak signal. Keep Lakbay open."
                } else {
                    "Look for the marker with the Lakbay name, usually near the entrance."
                },
            button = if (checking) "Cancel" else "Scan again",
            onButton = {},
            modifier = Modifier.align(Alignment.BottomCenter),
            kind = if (checking) ButtonKind.SECOND else ButtonKind.MAIN,
        )
    }
}
