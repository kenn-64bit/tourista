package ph.lakbay.medals.ui.shell

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.ui.unit.IntSize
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
import ph.lakbay.medals.ui.components.PageTransition
import ph.lakbay.medals.ui.components.TabTransition
import ph.lakbay.medals.ui.components.Toast
import ph.lakbay.medals.ui.components.ToastHost
import ph.lakbay.medals.ui.components.ToastKind
import ph.lakbay.medals.ui.components.ToastState
import ph.lakbay.medals.ui.components.reducedMotion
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
import ph.lakbay.medals.ui.theme.Motion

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

private data class Pane(
    val tab: Tab,
    val state: Loaded,
)

/** What lies over the tabs, if anything. */
private sealed interface Cover {
    data object None : Cover

    data object Scanner : Cover

    data object Manage : Cover

    data class Detail(
        val entry: MedalEntry,
    ) : Cover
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
    val still = reducedMotion()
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
    val opened = ready?.entries?.firstOrNull { it.id == openedMedal && it.earned }
    val cover =
        when {
            scanning && ready != null -> Cover.Scanner
            managing -> Cover.Manage
            opened != null -> Cover.Detail(opened)
            else -> Cover.None
        }

    val tabs: @Composable () -> Unit = {
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                TabTransition(
                    Pane(tab, loaded),
                    order = { it.tab.ordinal },
                    key = { it.tab to it.state::class },
                    // Two live maps at once would cost too much memory, so the loading map is simply replaced.
                    instant = { from, to -> from.tab == Tab.MAP && to.tab == Tab.MAP },
                ) { pane ->
                    Box(
                        Modifier
                            .fillMaxSize()
                            // The map draws under the status bar; its own controls keep clear of it.
                            .then(
                                if (pane.tab == Tab.MAP && pane.state !is Loaded.Failed) {
                                    Modifier
                                } else {
                                    Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
                                },
                            ).then(
                                when {
                                    typing -> Modifier.imePadding()
                                    pane.tab == Tab.PROFILE -> Modifier
                                    else -> Modifier.consumeWindowInsets(WindowInsets.navigationBars)
                                },
                            ),
                    ) {
                        when (pane.tab) {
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
                                when (val state = pane.state) {
                                    Loaded.Loading -> {
                                        if (pane.tab == Tab.MAP) {
                                            MapLoading()
                                        } else {
                                            MedalsLoading(medalsTab, onBack = { tab = Tab.MAP }) { medalsTab = it }
                                        }
                                    }

                                    is Loaded.Failed -> {
                                        val retry: () -> Unit = {
                                            loaded = Loaded.Loading
                                            reload++
                                        }
                                        val toMap: (() -> Unit)? =
                                            if (pane.tab == Tab.MEDALS) ({ tab = Tab.MAP }) else null
                                        MedalsFailed(state.message, retry, toMap)
                                    }

                                    is Loaded.Ready -> {
                                        if (pane.tab == Tab.MAP) {
                                            MapScreen(
                                                state.entries,
                                                mapMemory,
                                                onScan = { scanning = true },
                                                online = online,
                                                savedMap =
                                                    offlineMap.savedAt?.let {
                                                        "Map s" + savedLine(context, it).drop(1)
                                                    },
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
                    }
                }
                ToastHost(toasts, Modifier.align(Alignment.BottomCenter))
            }
            // The keyboard covers the bar, so it is left out while typing.
            // The profile pages have no bar; their back arrow leads to the map.
            AnimatedVisibility(
                visible = !typing && tab != Tab.PROFILE,
                enter = if (still) EnterTransition.None else expandVertically(barMotion(), Alignment.Top) + fadeIn(),
                exit = if (still) ExitTransition.None else shrinkVertically(barMotion(), Alignment.Top) + fadeOut(),
            ) {
                LakbayNavBar(NavItem.valueOf(tab.name), { item ->
                    when {
                        // Scanning is an action over the tabs, not a tab of its own.
                        item != NavItem.SCAN -> tab = Tab.valueOf(item.name)

                        !online -> toasts.show(Toast(ToastKind.INFO, "Scanning needs a connection."))

                        ready == null -> toasts.show(Toast(ToastKind.INFO, "Landmarks are still loading."))

                        else -> scanning = true
                    }
                })
            }
        }
    }

    PageTransition(
        cover,
        depth = { if (it == Cover.None) 0 else 1 },
        key = { it::class },
        rises = { it == Cover.Scanner },
    ) { shown ->
        when (shown) {
            Cover.None -> {
                tabs()
            }

            Cover.Scanner -> {
                ScannerScreen(
                    api,
                    ready?.entries.orEmpty(),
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
                        val won = ready?.entries?.firstOrNull { it.id == id }
                        if (!viewCase && won != null) {
                            val added = "${won.landmark.name} added"
                            toasts.show(Toast(ToastKind.MEDAL, added, "View", id) { openedMedal = id })
                        }
                    },
                )
            }

            Cover.Manage -> {
                Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
                    ManageLandmarksScreen(
                        api,
                        onBack = { managing = false },
                        onChanged = { reload++ },
                        onSignedOut = { onLeft(null) },
                    )
                }
            }

            // The detail page covers the whole screen, with no navigation bar.
            is Cover.Detail -> {
                MedalDetailScreen(shown.entry, onBack = { openedMedal = null }, online = online)
            }
        }
    }
}

private fun barMotion() = tween<IntSize>(Motion.SHEET_MS, easing = Motion.smooth)
