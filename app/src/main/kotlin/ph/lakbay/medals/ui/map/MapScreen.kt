package ph.lakbay.medals.ui.map

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.Point
import ph.lakbay.core.gallery.Directions
import ph.lakbay.core.gallery.MedalEntry
import ph.lakbay.medals.ui.MedalImage
import ph.lakbay.core.gallery.MapView as MapGeometry

private const val STYLE_URL = "https://tiles.openfreemap.org/styles/liberty"
private const val SOURCE_ID = "landmarks"
private const val LAYER_ID = "landmark-pins"
private const val ID_PROPERTY = "id"
private const val ICON_PROPERTY = "icon"
private const val FIT_PADDING_PX = 120
private const val COMPASS_SIDE_DP = 16
private const val COMPASS_BOTTOM_DP = 24
private const val ROTATE_START_DEGREES = 5f

private fun iconName(
    id: String,
    locked: Boolean,
) = if (locked) "pin-$id-locked" else "pin-$id"

/**
 * Map (spec section 5): each pin is the medal itself, in colour once collected. Tapping one opens its details.
 * [onScan] is null until the scanner exists, and then the details show no Scan QR button.
 */
@Composable
fun MapScreen(
    entries: List<MedalEntry>,
    onScan: ((MedalEntry) -> Unit)?,
) {
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    val selected = entries.firstOrNull { it.id == selectedId }

    Box(Modifier.fillMaxSize()) {
        MedalMap(entries, Modifier.fillMaxSize()) { selectedId = it }
        if (selected != null) {
            DetailsCard(
                selected,
                onScan?.let { scan -> { scan(selected) } },
                { selectedId = null },
                Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}

@Composable
private fun MedalMap(
    entries: List<MedalEntry>,
    modifier: Modifier,
    onPinTapped: (String) -> Unit,
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val density = LocalDensity.current.density
    val currentEntries by rememberUpdatedState(entries)
    val currentTap by rememberUpdatedState(onPinTapped)
    val view = remember { MapLibre.getInstance(context).let { MapView(context) } }
    var ready by remember { mutableStateOf<Pair<MapLibreMap, Style>?>(null) }

    DisposableEffect(view, lifecycle) {
        view.onCreate(null as Bundle?)
        view.getMapAsync { map ->
            tuneGestures(map, density)
            map.setStyle(Style.Builder().fromUri(STYLE_URL)) { style ->
                installPins(context, style, currentEntries)
                MapGeometry.boundsOf(currentEntries.map { it.server.latitude to it.server.longitude })?.let { b ->
                    val box = LatLngBounds.from(b.north, b.east, b.south, b.west)
                    map.moveCamera(CameraUpdateFactory.newLatLngBounds(box, FIT_PADDING_PX))
                }
                map.addOnMapClickListener { point ->
                    val hit = map.queryRenderedFeatures(map.projection.toScreenLocation(point), LAYER_ID).firstOrNull()
                    hit?.getStringProperty(ID_PROPERTY)?.let(currentTap)
                    hit != null
                }
                ready = map to style
            }
        }
        val observer =
            LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_START -> view.onStart()
                    Lifecycle.Event.ON_RESUME -> view.onResume()
                    Lifecycle.Event.ON_PAUSE -> view.onPause()
                    Lifecycle.Event.ON_STOP -> view.onStop()
                    else -> Unit
                }
            }
        lifecycle.addObserver(observer)
        // The view is created late, so catch up with the lifecycle state it missed.
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) view.onStart()
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) view.onResume()
        onDispose {
            lifecycle.removeObserver(observer)
            view.onPause()
            view.onStop()
            view.onDestroy()
        }
    }

    // When a medal is collected the pin changes from grey to colour.
    ready?.let { (_, style) -> LaunchedEffect(entries, style) { installPins(context, style, entries) } }

    AndroidView({ view }, modifier)
}

/**
 * Two-finger turning: a finished gesture must not leave a glide running that swallows the start of the next one,
 * and turning must still work once a pinch has begun. The compass sits at the bottom right, within thumb reach.
 */
private fun tuneGestures(
    map: MapLibreMap,
    density: Float,
) {
    map.uiSettings.apply {
        isScaleVelocityAnimationEnabled = false
        isRotateVelocityAnimationEnabled = false
        isFlingVelocityAnimationEnabled = false
        isDisableRotateWhenScaling = false
        compassGravity = Gravity.BOTTOM or Gravity.END
        setCompassMargins(0, 0, (COMPASS_SIDE_DP * density).toInt(), (COMPASS_BOTTOM_DP * density).toInt())
    }
    map.gesturesManager.rotateGestureDetector.angleThreshold = ROTATE_START_DEGREES
}

private fun installPins(
    context: Context,
    style: Style,
    entries: List<MedalEntry>,
) {
    for (entry in entries) {
        for (locked in listOf(false, true)) {
            val name = iconName(entry.id, locked)
            if (style.getImage(name) == null) {
                style.addImage(name, mapPin(if (locked) PIN_GREY_RGB else entry.landmark.fieldColorRgb))
            }
        }
    }
    val features =
        entries.map { entry ->
            Feature.fromGeometry(Point.fromLngLat(entry.server.longitude, entry.server.latitude)).also {
                it.addStringProperty(ID_PROPERTY, entry.id)
                it.addStringProperty(ICON_PROPERTY, iconName(entry.id, entry.locked))
            }
        }
    val collection = FeatureCollection.fromFeatures(features)
    val existing = style.getSourceAs<GeoJsonSource>(SOURCE_ID)
    if (existing != null) {
        existing.setGeoJson(collection)
        return
    }
    style.addSource(GeoJsonSource(SOURCE_ID, collection))
    style.addLayer(
        SymbolLayer(LAYER_ID, SOURCE_ID).withProperties(
            PropertyFactory.iconImage(Expression.get(ICON_PROPERTY)),
            PropertyFactory.iconAllowOverlap(true),
            PropertyFactory.iconIgnorePlacement(true),
            PropertyFactory.iconAnchor(Property.ICON_ANCHOR_BOTTOM),
            PropertyFactory.iconSize(0.6f),
        ),
    )
}

@Composable
private fun DetailsCard(
    entry: MedalEntry,
    onScan: (() -> Unit)?,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    Surface(
        modifier.fillMaxWidth().padding(12.dp),
        shape = MaterialTheme.shapes.large,
        tonalElevation = 6.dp,
        shadowElevation = 6.dp,
    ) {
        Column(
            Modifier.padding(16.dp).heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MedalImage(entry.id, Modifier.size(64.dp), locked = entry.locked, maxPx = 160)
                Column(Modifier.weight(1f)) {
                    Text(entry.landmark.name, style = MaterialTheme.typography.titleLarge)
                    Text(entry.landmark.town, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                TextButton(onClick = onClose) { Text("Close") }
            }
            Text(
                if (entry.earned) "You have this medal." else "Not collected yet.",
                color = MaterialTheme.colorScheme.secondary,
            )
            Text(entry.landmark.description)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { openDirections(context, entry) }) { Text("Directions") }
                if (onScan != null) Button(onClick = onScan) { Text("Scan QR") }
            }
        }
    }
}

/** Opens a maps app, or the web page when the phone has none. */
private fun openDirections(
    context: Context,
    entry: MedalEntry,
) {
    for (link in listOf(Directions.geoUri(entry.landmark), Directions.webUrl(entry.landmark))) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, link.toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return
        } catch (_: ActivityNotFoundException) {
            // No app handles this kind of link: try the next one.
        }
    }
}
