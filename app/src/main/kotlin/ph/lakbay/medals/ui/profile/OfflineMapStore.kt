package ph.lakbay.medals.ui.profile

import android.content.Context
import android.net.ConnectivityManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import org.maplibre.android.MapLibre
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.offline.OfflineManager
import org.maplibre.android.offline.OfflineRegion
import org.maplibre.android.offline.OfflineRegionError
import org.maplibre.android.offline.OfflineRegionStatus
import org.maplibre.android.offline.OfflineTilePyramidRegionDefinition
import ph.lakbay.core.gallery.OfflineArea

/**
 * Saves Cavite's map on the phone with MapLibre's own offline download, which is what OpenFreeMap's terms allow.
 * A download is only ever started by the person.
 */
class OfflineMapStore(
    private val context: Context,
) {
    private val prefs = context.getSharedPreferences("offline_map", Context.MODE_PRIVATE)

    /** When the saved map was made, or null when there is none. */
    var savedAt by mutableStateOf(prefs.getLong(SAVED, 0L).takeIf { it > 0 })
        private set

    var bytes by mutableStateOf(prefs.getLong(BYTES, 0L))
        private set

    /** Percent done while downloading, otherwise null. */
    var progress by mutableStateOf<Int?>(null)
        private set

    var problem by mutableStateOf<String?>(null)
        private set

    var wifiOnly by mutableStateOf(prefs.getBoolean(WIFI_ONLY, true))
        private set

    /** The download under way, and a number that changes when it is given up, so late callbacks are ignored. */
    private var pending: OfflineRegion? = null
    private var attempt = 0

    private fun manager(): OfflineManager {
        MapLibre.getInstance(context)
        return OfflineManager.getInstance(context)
    }

    fun chooseWifiOnly(only: Boolean) {
        wifiOnly = only
        prefs.edit { putBoolean(WIFI_ONLY, only) }
    }

    fun save() {
        if (progress != null) return
        val network = context.getSystemService(ConnectivityManager::class.java)
        problem =
            when {
                network.activeNetwork == null -> "Connect to the internet to save the map."
                wifiOnly && network.isActiveNetworkMetered -> "Connect to Wi-Fi, or turn off “Update over Wi-Fi only”."
                else -> null
            }
        if (problem != null) return
        progress = 0
        val mine = ++attempt

        val definition =
            OfflineTilePyramidRegionDefinition(
                DOWNLOAD_STYLE,
                LatLngBounds.from(OfflineArea.NORTH, OfflineArea.EAST, OfflineArea.SOUTH, OfflineArea.WEST),
                OfflineArea.MIN_ZOOM.toDouble(),
                OfflineArea.MAX_ZOOM.toDouble(),
                context.resources.displayMetrics.density,
                false,
            )
        manager().createOfflineRegion(
            definition,
            "Cavite".toByteArray(),
            object : OfflineManager.CreateOfflineRegionCallback {
                override fun onCreate(offlineRegion: OfflineRegion) {
                    if (mine == attempt) download(offlineRegion, mine) else offlineRegion.delete(ignore)
                }

                override fun onError(error: String) {
                    if (mine == attempt) fail(null)
                }
            },
        )
    }

    /** Gives up the download under way. A map saved earlier stays. */
    fun cancel() {
        attempt++
        pending?.let(::discard)
        pending = null
        progress = null
        problem = null
    }

    /** Clears what a download left behind when the app was closed in the middle of it. */
    fun tidy() {
        val keep = prefs.getLong(REGION, 0L)
        if (progress == null && (keep != 0L || savedAt == null)) deleteRegions(keep.takeIf { it != 0L })
    }

    private fun discard(region: OfflineRegion) {
        region.setDownloadState(OfflineRegion.STATE_INACTIVE)
        region.delete(ignore)
    }

    private fun download(
        region: OfflineRegion,
        mine: Int,
    ) {
        pending = region
        region.setObserver(
            object : OfflineRegion.OfflineRegionObserver {
                override fun onStatusChanged(status: OfflineRegionStatus) {
                    if (mine != attempt || progress == null) return
                    val network = context.getSystemService(ConnectivityManager::class.java)
                    if (status.completedResourceSize > OfflineArea.MAX_BYTES) {
                        fail(region)
                    } else if (status.isComplete) {
                        // Before the network check: a map that has fully arrived is kept.
                        finish(region, status.completedResourceSize)
                    } else if (wifiOnly && network.isActiveNetworkMetered) {
                        cancel()
                        problem = "Wi-Fi was lost, so saving stopped."
                    } else if (status.requiredResourceCount > 0) {
                        progress = (status.completedResourceCount * 100 / status.requiredResourceCount).toInt()
                    }
                }

                // MapLibre tries again by itself, so this only says what is happening.
                override fun onError(error: OfflineRegionError) {
                    if (mine == attempt) problem = "The connection dropped. Still trying."
                }

                override fun mapboxTileCountLimitExceeded(limit: Long) {
                    if (mine == attempt) fail(region)
                }
            },
        )
        region.setDownloadState(OfflineRegion.STATE_ACTIVE)
    }

    private fun finish(
        region: OfflineRegion,
        size: Long,
    ) {
        region.setDownloadState(OfflineRegion.STATE_INACTIVE)
        val now = System.currentTimeMillis()
        prefs.edit {
            putLong(SAVED, now)
            putLong(BYTES, size)
            putLong(REGION, region.id)
        }
        pending = null
        savedAt = now
        bytes = size
        progress = null
        problem = null
        // Only the newest copy is kept.
        deleteRegions(keep = region.id)
    }

    private fun fail(region: OfflineRegion?) {
        region?.let(::discard)
        pending = null
        progress = null
        problem = "The map couldn’t be saved. Try again."
    }

    fun remove() {
        cancel()
        savedAt = null
        bytes = 0
        prefs.edit {
            remove(SAVED)
            remove(BYTES)
            remove(REGION)
        }
        deleteRegions(keep = null)
    }

    private fun deleteRegions(keep: Long?) {
        manager().listOfflineRegions(
            object : OfflineManager.ListOfflineRegionsCallback {
                override fun onList(offlineRegions: Array<OfflineRegion>?) {
                    // A download started while the list was being read must not be caught by it.
                    offlineRegions.orEmpty().filter { it.id != keep && it.id != pending?.id }.forEach(::discard)
                }

                override fun onError(error: String) = Unit
            },
        )
    }

    private val ignore =
        object : OfflineRegion.OfflineRegionDeleteCallback {
            override fun onDelete() = Unit

            // A region that stays behind is cleared by the next save or remove.
            override fun onError(error: String) = Unit
        }

    private companion object {
        /**
         * The downloader only reads a style from the web. OpenFreeMap's own style uses the same tiles and fonts as
         * the app's, so what is saved for it serves the app's map too.
         */
        const val DOWNLOAD_STYLE = "https://tiles.openfreemap.org/styles/bright"

        const val SAVED = "saved_at"
        const val BYTES = "bytes"
        const val REGION = "region"
        const val WIFI_ONLY = "wifi_only"
    }
}
