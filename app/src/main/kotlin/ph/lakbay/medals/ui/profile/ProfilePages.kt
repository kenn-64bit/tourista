package ph.lakbay.medals.ui.profile

import android.text.format.DateFormat
import android.text.format.DateUtils
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.Style
import ph.lakbay.core.gallery.OfflineArea
import ph.lakbay.medals.LakbayApp
import ph.lakbay.medals.ui.components.ButtonKind
import ph.lakbay.medals.ui.components.Heading
import ph.lakbay.medals.ui.components.IconAction
import ph.lakbay.medals.ui.components.LakbayButton
import ph.lakbay.medals.ui.components.focusRing
import ph.lakbay.medals.ui.map.mapStyleJson
import ph.lakbay.medals.ui.map.rememberMapView
import ph.lakbay.medals.ui.theme.Corners
import ph.lakbay.medals.ui.theme.DarkColors
import ph.lakbay.medals.ui.theme.LakbayColors
import ph.lakbay.medals.ui.theme.LakbayTheme
import ph.lakbay.medals.ui.theme.LakbayType
import ph.lakbay.medals.ui.theme.LightColors
import ph.lakbay.medals.ui.theme.Space
import ph.lakbay.medals.ui.theme.ThemeMode
import java.util.Date
import java.util.Locale

/** A page under the profile: the back arrow, the title and its content. */
@Composable
fun SubPage(
    title: String,
    onBack: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(Modifier.fillMaxSize().navigationBarsPadding()) {
        IconAction("back", "Back to profile", onBack, Modifier.padding(start = Space.m, top = Space.xs))
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = Space.xxl),
        ) {
            Heading(title, Modifier.padding(top = Space.s, bottom = Space.l))
            content()
        }
    }
}

@Composable
fun AppearancePage(onBack: () -> Unit) {
    val appearance = (LocalContext.current.applicationContext as LakbayApp).appearance
    val colors = LakbayTheme.colors
    SubPage("Appearance", onBack) {
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(Space.m)) {
            for (mode in ThemeMode.entries) {
                val on = appearance.mode == mode
                val note =
                    when (mode) {
                        ThemeMode.SYSTEM -> "Follows your phone’s setting"
                        ThemeMode.LIGHT -> "Bone white background"
                        ThemeMode.DARK -> "Jet black background"
                    }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 98.dp)
                        .focusRing(Corners.card)
                        .border(
                            if (on) 2.dp else 1.dp,
                            if (on) colors.textPrimary else colors.borderMarker,
                            RoundedCornerShape(Corners.card),
                        ).selectable(on, role = Role.RadioButton) { appearance.choose(mode) }
                        .padding(Space.l),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Space.l),
                ) {
                    RadioButton(
                        on,
                        onClick = null,
                        colors =
                            RadioButtonDefaults.colors(
                                selectedColor = colors.textLink,
                                unselectedColor = colors.textSecondary,
                            ),
                    )
                    Column(Modifier.weight(1f)) {
                        Text(
                            mode.label,
                            style = LakbayType.label.copy(fontWeight = FontWeight.Bold),
                            color = colors.textPrimary,
                        )
                        Text(note, style = LakbayType.bodySmall, color = colors.textSecondary)
                    }
                    PhonePicture(
                        if (mode == ThemeMode.DARK) DarkColors else LightColors,
                        if (mode == ThemeMode.SYSTEM) DarkColors else null,
                    )
                }
            }
        }
        Text(
            "Changes right away on this phone. The scanner stays dark in both.",
            Modifier.padding(vertical = Space.xl),
            style = LakbayType.body,
            color = colors.textSecondary,
        )
    }
}

/** A small drawing of a phone in one mode, or split between two. */
@Composable
private fun PhonePicture(
    first: LakbayColors,
    half: LakbayColors?,
) {
    val edge = LakbayTheme.colors.borderMarker
    Canvas(Modifier.size(52.dp, 72.dp).clip(RoundedCornerShape(8.dp)).border(1.dp, edge, RoundedCornerShape(8.dp))) {
        fun screen(colors: LakbayColors) {
            drawRect(colors.background)
            val round = CornerRadius(3.dp.toPx())
            val bar = Size(size.width - 16.dp.toPx(), 8.dp.toPx())
            drawRoundRect(colors.textPrimary, Offset(8.dp.toPx(), 10.dp.toPx()), Size(bar.width / 2, bar.height), round)
            drawRoundRect(colors.surfaceCard, Offset(8.dp.toPx(), 26.dp.toPx()), Size(bar.width, 22.dp.toPx()), round)
            drawRoundRect(colors.buttonMain.middle, Offset(8.dp.toPx(), 54.dp.toPx()), bar, round)
        }
        screen(first)
        if (half != null) {
            drawContext.canvas.save()
            drawContext.transform.clipRect(left = size.width / 2)
            screen(half)
            drawContext.canvas.restore()
        }
    }
}

internal fun savedLine(
    context: android.content.Context,
    millis: Long,
): String {
    val time = DateFormat.getTimeFormat(context).format(Date(millis))
    return if (DateUtils.isToday(millis)) {
        "Saved today at $time"
    } else {
        "Saved ${DateFormat.getMediumDateFormat(context).format(Date(millis))} at $time"
    }
}

@Composable
fun OfflineMapPage(onBack: () -> Unit) {
    val context = LocalContext.current
    val store = (context.applicationContext as LakbayApp).offlineMap
    val colors = LakbayTheme.colors
    LaunchedEffect(store) { store.tidy() }
    SubPage("Offline map", onBack) {
        CavitePreview()
        Heading(
            "Cavite",
            Modifier.padding(top = Space.l),
            style = LakbayType.titleMd,
        )
        val saved = store.savedAt
        val line =
            when {
                saved != null -> {
                    val size = String.format(Locale.US, "%.0f", store.bytes / 1_000_000f)
                    "${savedLine(context, saved)}. Uses $size MB."
                }

                else -> {
                    "Not saved on this phone. Takes under ${OfflineArea.MAX_BYTES / 1_000_000} MB."
                }
            }
        Text(line, style = LakbayType.body, color = colors.textSecondary)
        Text(
            "Landmarks and roads stay visible without a signal. Directions still need a connection.",
            Modifier.padding(top = Space.l),
            style = LakbayType.body,
            color = colors.textSecondary,
        )
        Row(
            Modifier
                .fillMaxWidth()
                .padding(top = Space.l)
                .heightIn(min = 56.dp)
                .toggleable(store.wifiOnly, role = Role.Checkbox, onValueChange = store::chooseWifiOnly),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Update over Wi-Fi only", Modifier.weight(1f), style = LakbayType.label, color = colors.textPrimary)
            Checkbox(
                store.wifiOnly,
                onCheckedChange = null,
                colors =
                    CheckboxDefaults.colors(
                        checkedColor = colors.textLink,
                        checkmarkColor = colors.background,
                        uncheckedColor = colors.textSecondary,
                    ),
            )
        }
        store.problem?.let {
            Text(it, Modifier.padding(bottom = Space.s), style = LakbayType.error, color = colors.textDanger)
        }
        val progress = store.progress
        val label =
            when {
                progress != null -> "Saving… $progress%"
                saved != null -> "Update map"
                else -> "Save map"
            }
        LakbayButton(label, store::save, Modifier.fillMaxWidth().padding(top = Space.s), loading = progress != null)
        if (saved != null || progress != null) {
            LakbayButton(
                if (progress != null) "Stop saving" else "Remove from phone",
                if (progress != null) store::cancel else store::remove,
                Modifier.fillMaxWidth().padding(vertical = Space.l),
                kind = ButtonKind.SECOND,
            )
        }
    }
}

/** A still picture of the area that gets saved. */
@Composable
private fun CavitePreview() {
    val colors = LakbayTheme.colors.map
    val view = rememberMapView(colors.water.toArgb())
    LaunchedEffect(view, colors) {
        view.getMapAsync { map ->
            map.uiSettings.setAllGesturesEnabled(false)
            map.uiSettings.isLogoEnabled = false
            map.uiSettings.isAttributionEnabled = false
            val box = LatLngBounds.from(OfflineArea.NORTH, OfflineArea.EAST, OfflineArea.SOUTH, OfflineArea.WEST)
            // Framed once the style is in, when the view has its size.
            map.setStyle(Style.Builder().fromJson(mapStyleJson(colors))) {
                map.moveCamera(CameraUpdateFactory.newLatLngBounds(box, 0))
            }
        }
    }
    AndroidView({ view }, Modifier.fillMaxWidth().height(180.dp).clip(RoundedCornerShape(Corners.card)))
    Text(
        "© OpenMapTiles, data from OpenStreetMap",
        style = LakbayType.caption,
        color = LakbayTheme.colors.textSecondary,
    )
}
