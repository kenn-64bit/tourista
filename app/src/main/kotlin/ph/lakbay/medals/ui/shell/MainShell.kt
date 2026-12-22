package ph.lakbay.medals.ui.shell

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ph.lakbay.core.api.ApiError
import ph.lakbay.core.api.ApiResult
import ph.lakbay.core.api.LakbayApi
import ph.lakbay.core.auth.plainMessage
import ph.lakbay.core.gallery.Gallery
import ph.lakbay.core.gallery.MedalEntry
import ph.lakbay.medals.LakbayApp
import ph.lakbay.medals.ui.admin.ManageLandmarksScreen
import ph.lakbay.medals.ui.components.LakbayNavBar
import ph.lakbay.medals.ui.components.NavItem
import ph.lakbay.medals.ui.components.Toast
import ph.lakbay.medals.ui.components.ToastHost
import ph.lakbay.medals.ui.components.ToastKind
import ph.lakbay.medals.ui.components.ToastState
import ph.lakbay.medals.ui.map.MapLoading
import ph.lakbay.medals.ui.map.MapMemory
import ph.lakbay.medals.ui.map.MapScreen
import ph.lakbay.medals.ui.medals.MedalDetailScreen
import ph.lakbay.medals.ui.medals.MedalsFailed
import ph.lakbay.medals.ui.medals.MedalsLoading
import ph.lakbay.medals.ui.medals.MedalsScreen
import ph.lakbay.medals.ui.profile.ProfileScreen
import ph.lakbay.medals.ui.profile.savedLine
import ph.lakbay.medals.ui.scan.ScannerScreen

private const val DROPPED = "The connection dropped. Medals you’ve earned are saved to your account."

private enum class Tab { MAP, MEDALS, PROFILE }

private sealed interface Loaded {
    data object Loading : Loaded

    data class Ready(
        val entries: List<MedalEntry>,
    ) : Loaded

    data class Failed(
        val message: String,
    ) : Loaded
}

/** The signed-in app: Map, Medals and Profile. The scanner joins in the next step. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MainShell(
    api: LakbayApi,
    email: String,
    resumeTick: Int,
    startOnMedals: Boolean,
    onLeft: (String?) -> Unit,
) {
    var tab by rememberSaveable { mutableStateOf(if (startOnMedals) Tab.MEDALS else Tab.MAP) }
    var reload by remember { mutableIntStateOf(0) }
    var loaded by remember { mutableStateOf<Loaded>(Loaded.Loading) }
    var managing by rememberSaveable { mutableStateOf(false) }
    var scanning by rememberSaveable { mutableStateOf(false) }
    val toasts = remember { ToastState() }
    // The name on the reveal's card. The email stands in until the profile arrives.
    val collector by produceState(email, email) {
        val result = withContext(Dispatchers.IO) { api.profile() }
        if (result is ApiResult.Ok) value = result.value.displayName
    }
    val mapMemory = rememberSaveable(saver = MapMemory.Saver) { MapMemory() }
    val typing = WindowInsets.isImeVisible
    val online = rememberOnline()
    val context = LocalContext.current
    val offlineMap = (context.applicationContext as LakbayApp).offlineMap
    var medalsTab by rememberSaveable { mutableIntStateOf(0) }
    var openedMedal by rememberSaveable { mutableStateOf<String?>(null) }

    // The server decides what this person may see, so the list is asked for again each time the app comes back.
    LaunchedEffect(resumeTick, reload, online) {
        when (val result = withContext(Dispatchers.IO) { api.catalogue() }) {
            is ApiResult.Ok -> {
                loaded = Loaded.Ready(Gallery.entries(result.value))
            }

            is ApiResult.Failure -> {
                if (result.error == ApiError.NOT_SIGNED_IN) onLeft(null)
                // Keep showing what we already had when a refresh fails.
                if (loaded !is Loaded.Ready) {
                    val dropped = result.error == ApiError.NETWORK
                    loaded = Loaded.Failed(if (dropped) DROPPED else result.error.plainMessage())
                }
            }
        }
    }

    val ready = loaded as? Loaded.Ready
    if (scanning && ready != null) {
        ScannerScreen(
            api,
            ready.entries,
            collector = collector,
            onChanged = { reload++ },
            onClose = { message ->
                message?.let { toasts.show(Toast(ToastKind.INFO, it)) }
                scanning = false
            },
            onRevealDone = { id, viewCase ->
                scanning = false
                tab = Tab.MEDALS
                medalsTab = if (viewCase) 1 else 0
                val won = ready.entries.firstOrNull { it.id == id }
                if (!viewCase && won != null) {
                    val added = "${won.landmark.name} added"
                    toasts.show(Toast(ToastKind.MEDAL, added, "View", id) { openedMedal = id })
                }
            },
        )
        return
    }

    if (managing) {
        Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            ManageLandmarksScreen(
                api,
                onBack = { managing = false },
                onChanged = { reload++ },
                onSignedOut = { onLeft(null) },
            )
        }
        return
    }

    // The detail page covers the whole screen, with no navigation bar.
    val opened = ready?.entries?.firstOrNull { it.id == openedMedal && it.earned }
    if (opened != null) {
        MedalDetailScreen(opened, onBack = { openedMedal = null }, online = online)
        return
    }

    Column(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                // The map draws under the status bar; its own controls keep clear of it.
                .then(
                    if (tab == Tab.MAP && loaded !is Loaded.Failed) {
                        Modifier
                    } else {
                        Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
                    },
                ).then(
                    when {
                        typing -> Modifier.imePadding()
                        tab == Tab.PROFILE -> Modifier
                        else -> Modifier.consumeWindowInsets(WindowInsets.navigationBars)
                    },
                ),
        ) {
            when (tab) {
                Tab.PROFILE -> {
                    ProfileScreen(
                        api,
                        email,
                        entries = ready?.entries.orEmpty(),
                        onLeft = onLeft,
                        onManage = { managing = true },
                        onBack = { tab = Tab.MAP },
                        onMedals = { tab = Tab.MEDALS },
                    )
                }

                else -> {
                    when (val state = loaded) {
                        Loaded.Loading -> {
                            if (tab == Tab.MAP) MapLoading() else MedalsLoading(medalsTab) { medalsTab = it }
                        }

                        is Loaded.Failed -> {
                            val retry: () -> Unit = {
                                loaded = Loaded.Loading
                                reload++
                            }
                            MedalsFailed(state.message, retry, if (tab == Tab.MEDALS) ({ tab = Tab.MAP }) else null)
                        }

                        is Loaded.Ready -> {
                            if (tab == Tab.MAP) {
                                MapScreen(
                                    state.entries,
                                    mapMemory,
                                    onScan = { scanning = true },
                                    online = online,
                                    savedMap =
                                        offlineMap.savedAt?.let { "Map s" + savedLine(context, it).drop(1) },
                                )
                            } else {
                                MedalsScreen(
                                    state.entries,
                                    medalsTab,
                                    onTab = { medalsTab = it },
                                    onOpen = { openedMedal = it },
                                    onOpenMap = { tab = Tab.MAP },
                                )
                            }
                        }
                    }
                }
            }
            ToastHost(toasts, Modifier.align(Alignment.BottomCenter))
        }
        // The keyboard covers the bar, so it is left out while typing.
        // The profile pages have no bar; their back arrow leads to the map.
        if (!typing && tab != Tab.PROFILE) LakbayNavBar(NavItem.valueOf(tab.name), { tab = Tab.valueOf(it.name) })
    }
}
