package ph.lakbay.medals.ui.map

import android.content.Context
import android.graphics.PointF
import android.graphics.RectF
import android.os.Bundle
import android.view.Gravity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonOptions
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.Point
import ph.lakbay.core.gallery.MedalEntry
import ph.lakbay.core.gallery.OfflineArea
import ph.lakbay.medals.ui.theme.LakbayTheme
import ph.lakbay.core.gallery.MapView as MapGeometry

private const val PINS = "landmarks"
private const val CHOSEN = "chosen"
private const val PIN_LAYER = "landmark-pins"
private const val GROUP_LAYER = "landmark-groups"
private const val CHOSEN_LAYER = "chosen-pin"
private const val ID = "id"
private const val ICON = "icon"
private const val COUNT = "point_count"
private const val RING = "group-ring"
private const val CLUSTER_RADIUS = 36
private const val CLUSTER_MAX_ZOOM = 16
private const val ROTATE_START_DEGREES = 5f
private const val TAP_SLOP_DP = 14
private const val EDGE_DP = 40
private const val TOP_ROOM_DP = 180
private const val BOTTOM_ROOM_DP = 360

/** A group of pins whose sheet is open: where it sits and which landmarks are in it. */
data class PinGroup(
    val latitude: Double,
    val longitude: Double,
    val ids: List<String>,
)

/** What the Map screen can ask of the live map. */
@Stable
class MapHandle {
    internal var map: MapLibreMap? = null

    /** Where the person left the map: latitude, longitude, zoom and bearing. Kept while other tabs are open. */
    var camera: List<Double> = emptyList()

    /** Degrees the map is turned from north, for the compass button. */
    var bearing by mutableFloatStateOf(0f)
        internal set

    fun zoomIn() {
        map?.animateCamera(CameraUpdateFactory.zoomIn())
    }

    fun zoomOut() {
        map?.animateCamera(CameraUpdateFactory.zoomOut())
    }

    /** Faces north again and brings every landmark back into view. */
    fun recenter(
        entries: List<MedalEntry>,
        density: Float,
    ) {
        val edge = (EDGE_DP * density).toInt()
        val top = (TOP_ROOM_DP * density).toInt()
        val bottom = (BOTTOM_ROOM_DP * density).toInt()
        map?.animateCamera(
            CameraUpdateFactory.newLatLngBounds(boundsFor(entries), 0.0, 0.0, edge, top, edge, bottom),
        )
    }

    fun show(entry: MedalEntry) {
        val spot = LatLng(entry.server.latitude, entry.server.longitude)
        map?.animateCamera(CameraUpdateFactory.newLatLng(spot))
    }
}

/** The live map with a pin for every landmark. [onTap] gets a landmark id, or null for the bare map. */
@Composable
fun LandmarkMap(
    entries: List<MedalEntry>,
    selectedId: String?,
    group: PinGroup?,
    handle: MapHandle,
    onTap: (String?) -> Unit,
    onGroup: (PinGroup?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val density = LocalDensity.current.density
    val colors = LakbayTheme.colors.map
    val currentEntries by rememberUpdatedState(entries)
    val currentTap by rememberUpdatedState(onTap)
    val currentGroup by rememberUpdatedState(onGroup)
    val view = rememberMapView(colors.water.toArgb())
    var map by remember { mutableStateOf<MapLibreMap?>(null) }
    var style by remember { mutableStateOf<Style?>(null) }

    LaunchedEffect(view) {
        view.getMapAsync { ready ->
            tune(ready, density)
            frame(ready, currentEntries, handle, density)
            listen(ready, density, { currentTap(it) }, { currentGroup(it) })
            ready.addOnCameraMoveListener { handle.bearing = ready.cameraPosition.bearing.toFloat() }
            handle.bearing = ready.cameraPosition.bearing.toFloat()
            ready.addOnCameraIdleListener {
                val now = ready.cameraPosition
                now.target?.let { handle.camera = listOf(it.latitude, it.longitude, now.zoom, now.bearing) }
            }
            handle.map = ready
            map = ready
        }
    }
    DisposableEffect(handle) { onDispose { handle.map = null } }

    // A new style for the other mode drops the pins, so they are put back once it has loaded.
    map?.let { ready ->
        LaunchedEffect(ready, colors) {
            style = null
            ready.setStyle(Style.Builder().fromJson(mapStyleJson(colors))) { style = it }
        }
    }
    style?.let { loaded ->
        LaunchedEffect(loaded, entries, selectedId, group) {
            if (loaded.isFullyLoaded) draw(context, loaded, entries, selectedId, group)
        }
    }

    AndroidView({ view }, modifier)
}

/** A map view that follows the screen's lifecycle and is destroyed with it. */
@Composable
internal fun rememberMapView(water: Int): MapView {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val view =
        remember {
            MapLibre.getInstance(context)
            val options =
                MapLibreMapOptions
                    .createFromAttributes(context)
                    .foregroundLoadColor(water)
                    // Drawn as an ordinary view, so it layers with the sheets and keeps its true colors.
                    .textureMode(true)
            MapView(context, options).apply {
                // Android's focus highlight would gray the whole map. The zoom buttons show keyboard focus instead.
                defaultFocusHighlightEnabled = false
                onCreate(null as Bundle?)
            }
        }
    DisposableEffect(view, lifecycle) {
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
    return view
}

private fun tune(
    map: MapLibreMap,
    density: Float,
) {
    map.uiSettings.apply {
        // A finished gesture must not leave a glide running that swallows the start of the next one.
        isScaleVelocityAnimationEnabled = false
        isRotateVelocityAnimationEnabled = false
        isFlingVelocityAnimationEnabled = false
        isDisableRotateWhenScaling = false
        // The credits have their own button on the screen.
        isLogoEnabled = false
        isAttributionEnabled = false
        // The screen has its own compass button, with the other map controls.
        isCompassEnabled = false
    }
    map.gesturesManager.rotateGestureDetector.angleThreshold = ROTATE_START_DEGREES
}

private fun frame(
    map: MapLibreMap,
    entries: List<MedalEntry>,
    handle: MapHandle,
    density: Float,
) {
    val saved = handle.camera
    if (saved.isNotEmpty()) {
        val position =
            CameraPosition
                .Builder()
                .target(LatLng(saved[0], saved[1]))
                .zoom(saved[2])
                .bearing(saved[3])
                .build()
        map.cameraPosition = position
        return
    }
    val bounds = boundsFor(entries)
    val edge = (EDGE_DP * density).toInt()
    map.moveCamera(
        CameraUpdateFactory.newLatLngBounds(
            bounds,
            edge,
            (TOP_ROOM_DP * density).toInt(),
            edge,
            (BOTTOM_ROOM_DP * density).toInt(),
        ),
    )
}

private fun boundsFor(entries: List<MedalEntry>): LatLngBounds {
    val box = MapGeometry.boundsOf(entries.map { it.server.latitude to it.server.longitude })
    // Nothing to frame yet: show the province.
    return if (box == null) {
        LatLngBounds.from(OfflineArea.NORTH, OfflineArea.EAST, OfflineArea.SOUTH, OfflineArea.WEST)
    } else {
        LatLngBounds.from(box.north, box.east, box.south, box.west)
    }
}

private fun listen(
    map: MapLibreMap,
    density: Float,
    onTap: (String?) -> Unit,
    onGroup: (PinGroup?) -> Unit,
) {
    var zoom = map.cameraPosition.zoom
    map.addOnCameraIdleListener {
        val now = map.cameraPosition
        // Zooming regroups the pins, so an open group no longer stands for what is on screen.
        if (now.zoom != zoom) onGroup(null)
        zoom = now.zoom
    }
    map.addOnMapClickListener { point ->
        val at: PointF = map.projection.toScreenLocation(point)
        val slop = TAP_SLOP_DP * density
        val area = RectF(at.x - slop, at.y - slop, at.x + slop, at.y + slop)
        val pin =
            map.queryRenderedFeatures(area, CHOSEN_LAYER, PIN_LAYER).firstOrNull { it.hasProperty(ID) }
        if (pin != null) {
            onGroup(null)
            onTap(pin.getStringProperty(ID))
            return@addOnMapClickListener true
        }
        val cluster = map.queryRenderedFeatures(area, GROUP_LAYER).firstOrNull()
        val spot = cluster?.geometry() as? Point
        val source = map.style?.getSourceAs<GeoJsonSource>(PINS)
        if (cluster != null && spot != null && source != null) {
            val count = cluster.getNumberProperty(COUNT).toLong()
            val ids =
                source
                    .getClusterLeaves(cluster, count, 0)
                    .features()
                    .orEmpty()
                    .map { it.getStringProperty(ID) }
            onTap(null)
            onGroup(PinGroup(spot.latitude(), spot.longitude(), ids))
        } else {
            onGroup(null)
            onTap(null)
        }
        true
    }
}

private fun feature(
    entry: MedalEntry,
    state: PinState,
) = Feature.fromGeometry(Point.fromLngLat(entry.server.longitude, entry.server.latitude)).also {
    it.addStringProperty(ID, entry.id)
    it.addStringProperty(ICON, pinName(entry.landmark.shape, state))
}

private fun draw(
    context: Context,
    style: Style,
    entries: List<MedalEntry>,
    selectedId: String?,
    group: PinGroup?,
) {
    for (entry in entries) {
        for (state in PinState.entries) {
            val name = pinName(entry.landmark.shape, state)
            if (style.getImage(name) == null) style.addImage(name, pinBitmap(context, name))
        }
    }
    for (count in 2..entries.size) {
        if (style.getImage("group-$count") == null) style.addImage("group-$count", groupBitmap(context, count))
    }
    if (style.getImage(RING) == null) style.addImage(RING, ringBitmap(context))

    val grouped =
        entries
            .filter { it.id != selectedId }
            .map { feature(it, if (it.earned) PinState.COLLECTED else PinState.OPEN) }
    val chosen =
        entries.filter { it.id == selectedId }.map { feature(it, PinState.SELECTED) } +
            listOfNotNull(
                group?.let { spot ->
                    Feature.fromGeometry(Point.fromLngLat(spot.longitude, spot.latitude)).also {
                        it.addStringProperty(ICON, RING)
                    }
                },
            )

    val pins = style.getSourceAs<GeoJsonSource>(PINS)
    if (pins != null) {
        pins.setGeoJson(FeatureCollection.fromFeatures(grouped))
        style.getSourceAs<GeoJsonSource>(CHOSEN)?.setGeoJson(FeatureCollection.fromFeatures(chosen))
        return
    }
    val options =
        GeoJsonOptions().withCluster(true).withClusterRadius(CLUSTER_RADIUS).withClusterMaxZoom(CLUSTER_MAX_ZOOM)
    style.addSource(GeoJsonSource(PINS, FeatureCollection.fromFeatures(grouped), options))
    style.addSource(GeoJsonSource(CHOSEN, FeatureCollection.fromFeatures(chosen)))
    style.addLayer(
        SymbolLayer(PIN_LAYER, PINS)
            .withProperties(*pinLook(Expression.get(ICON)))
            .withFilter(Expression.not(Expression.has(COUNT))),
    )
    style.addLayer(
        SymbolLayer(GROUP_LAYER, PINS)
            .withProperties(
                PropertyFactory.iconImage(
                    Expression.concat(Expression.literal("group-"), Expression.toString(Expression.get(COUNT))),
                ),
                PropertyFactory.iconAllowOverlap(true),
                PropertyFactory.iconIgnorePlacement(true),
            ).withFilter(Expression.has(COUNT)),
    )
    style.addLayer(
        SymbolLayer(CHOSEN_LAYER, CHOSEN).withProperties(
            *pinLook(Expression.get(ICON)),
            // The ring sits on its point; a pin stands on its tip.
            PropertyFactory.iconAnchor(
                Expression.match(
                    Expression.get(ICON),
                    Expression.literal(Property.ICON_ANCHOR_BOTTOM),
                    Expression.stop(RING, Property.ICON_ANCHOR_CENTER),
                ),
            ),
            PropertyFactory.iconOffset(
                Expression.match(
                    Expression.get(ICON),
                    Expression.literal(arrayOf<Any>(0f, PIN_TIP_GAP_DP)),
                    Expression.stop(RING, Expression.literal(arrayOf<Any>(0f, 0f))),
                ),
            ),
        ),
    )
}

private fun pinLook(icon: Expression) =
    arrayOf(
        PropertyFactory.iconImage(icon),
        PropertyFactory.iconAllowOverlap(true),
        PropertyFactory.iconIgnorePlacement(true),
        PropertyFactory.iconAnchor(Property.ICON_ANCHOR_BOTTOM),
        PropertyFactory.iconOffset(arrayOf(0f, PIN_TIP_GAP_DP)),
    )
