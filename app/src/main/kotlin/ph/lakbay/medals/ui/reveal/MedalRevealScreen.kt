package ph.lakbay.medals.ui.reveal

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.graphics.withTranslation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ph.lakbay.core.MedalShape
import ph.lakbay.core.gallery.MedalEntry
import ph.lakbay.core.reveal.RevealTimeline
import ph.lakbay.medals.ui.components.Heading
import ph.lakbay.medals.ui.components.HexagonShape
import ph.lakbay.medals.ui.components.IconAction
import ph.lakbay.medals.ui.components.LakbayButton
import ph.lakbay.medals.ui.components.LinkButton
import ph.lakbay.medals.ui.components.ProgressMarkers
import ph.lakbay.medals.ui.components.reducedMotion
import ph.lakbay.medals.ui.components.rememberSeconds
import ph.lakbay.medals.ui.loadMedalBitmap
import ph.lakbay.medals.ui.medals.FlippableMedal
import ph.lakbay.medals.ui.medals.MedalMotion
import ph.lakbay.medals.ui.theme.Corners
import ph.lakbay.medals.ui.theme.FixedColors
import ph.lakbay.medals.ui.theme.LakbayTheme
import ph.lakbay.medals.ui.theme.LakbayType
import ph.lakbay.medals.ui.theme.Space
import kotlin.math.max

private const val MEDAL_BOX = 260f
private const val MEDAL_CENTER_Y = 246f
private const val TEXT_TOP = 425f
private const val TEXT_RISE = 14f
private const val NANOS = 1_000_000_000f

/** What the reveal shows about the medal just earned. */
class RevealFacts(
    val entry: MedalEntry,
    /** Landmark shapes with the collected ones first, for the progress markers. */
    val shapes: List<MedalShape>,
    val earned: Int,
    val collector: String,
    val received: String,
)

private class Loaded(
    val medal: Bitmap?,
)

/**
 * The 9.4 second reveal of design section 7, played once for a new medal. With animations turned off it opens on
 * the last frame.
 */
@Composable
fun MedalRevealScreen(
    facts: RevealFacts,
    onClose: () -> Unit,
    onViewCase: () -> Unit,
) {
    val context = LocalContext.current
    val colors = LakbayTheme.colors
    // The medal is loaded before the first frame, so it never pops in.
    val loaded by produceState<Loaded?>(null, facts.entry.id) {
        value =
            Loaded(
                withContext(Dispatchers.IO) {
                    loadMedalBitmap(context, facts.entry.id, back = false, maxPx = 512)?.asAndroidBitmap()
                },
            )
    }
    BackHandler(onBack = onClose)
    val bitmap = loaded
    if (bitmap == null) {
        Box(Modifier.fillMaxSize().background(colors.background))
        return
    }

    val still = reducedMotion()
    var finished by rememberSaveable { mutableStateOf(still) }
    var replays by rememberSaveable { mutableIntStateOf(0) }
    val time = remember { mutableFloatStateOf(if (finished) RevealTimeline.END else 0f) }
    LaunchedEffect(replays, finished) {
        if (finished) {
            time.floatValue = RevealTimeline.END
            return@LaunchedEffect
        }
        time.floatValue = 0f
        var start = -1L
        while (time.floatValue < RevealTimeline.END) {
            withFrameNanos { now ->
                if (start < 0) start = now
                time.floatValue = minOf((now - start) / NANOS, RevealTimeline.END)
            }
        }
    }
    val ready by remember { derivedStateOf { time.floatValue >= RevealTimeline.READY } }
    val medalShown by remember { derivedStateOf { time.floatValue >= RevealTimeline.medalShown } }

    val scene =
        remember(colors, bitmap) {
            RevealScene(
                context,
                colors.isDark,
                RevealPaints(
                    background = colors.background.toArgb(),
                    star = (if (colors.isDark) colors.textPrimary else colors.borderMarker).toArgb(),
                    rim = colors.accent.toArgb(),
                    flash = FixedColors.flash.toArgb(),
                ),
                bitmap.medal,
            )
        }

    val seconds = rememberSeconds()

    BoxWithConstraints(Modifier.fillMaxSize().background(colors.background)) {
        val density = LocalDensity.current.density
        // The frame covers the screen and stays centred across.
        val scale = max(maxWidth.value / FRAME_WIDTH, maxHeight.value / FRAME_HEIGHT)
        val left = (maxWidth.value - FRAME_WIDTH * scale) / 2f

        // Reading the time while drawing repaints a frame without composing the screen again.
        fun Modifier.drawFrame(draw: android.graphics.Canvas.(Float) -> Unit) =
            graphicsLayer().drawBehind {
                drawIntoCanvas {
                    it.nativeCanvas.withTranslation(left * density, 0f) {
                        scale(scale * density, scale * density)
                        draw(time.floatValue)
                    }
                }
            }

        Box(Modifier.fillMaxSize().drawFrame { scene.stage(this, it, seconds.value) })

        if (medalShown) {
            val side = MEDAL_BOX * scale
            val motion =
                remember(replays) {
                    MedalMotion(
                        spin = { RevealTimeline.medalTurn.at(time.floatValue) % 360f },
                        gleam = { RevealTimeline.bigShine.at(time.floatValue).takeIf { it > 0f && it < 100f } },
                        shine = { RevealTimeline.restingShine.at(time.floatValue) },
                    )
                }
            androidx.compose.runtime.key(replays) {
                FlippableMedal(
                    facts.entry.id,
                    facts.entry.landmark.name,
                    Modifier
                        .offset(
                            (left + FRAME_WIDTH / 2 * scale - side / 2).dp,
                            (MEDAL_CENTER_Y * scale - side / 2).dp,
                        ).size(side.dp)
                        .graphicsLayer {
                            val t = time.floatValue
                            translationY = RevealTimeline.medalY.at(t) * scale * density
                            scaleX = RevealTimeline.medalScale.at(t)
                            scaleY = scaleX
                        },
                    rim = 5.dp,
                    motion = motion,
                    enabled = ready,
                )
            }
        }

        Box(Modifier.fillMaxSize().drawFrame { scene.sparkle(this, it, confetti = !still) })

        RevealText(facts, { time.floatValue }, ready, (TEXT_TOP * scale).dp, onViewCase)

        Box(Modifier.fillMaxSize().drawFrame { scene.box(this, it) })

        Box(Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = Space.m, vertical = Space.xs)) {
            if (ready) {
                IconAction("close", "Close", onClose, Modifier.align(Alignment.TopStart))
                if (!still) {
                    IconAction(
                        "replay",
                        "Replay animation",
                        {
                            replays++
                            finished = false
                        },
                        Modifier.align(Alignment.TopEnd),
                    )
                }
            } else {
                LinkButton("Skip", { finished = true }, Modifier.align(Alignment.TopEnd))
            }
        }
    }
}

/** The name, the count, the markers, the collector's card and the button, each rising in turn. */
@Composable
private fun RevealText(
    facts: RevealFacts,
    time: () -> Float,
    ready: Boolean,
    top: androidx.compose.ui.unit.Dp,
    onViewCase: () -> Unit,
) {
    val colors = LakbayTheme.colors

    fun Modifier.rise(block: Int) =
        graphicsLayer {
            val arrived = RevealTimeline.textIn(block, time())
            alpha = arrived
            translationY = (1f - arrived) * TEXT_RISE.dp.toPx()
        }
    Column(Modifier.fillMaxSize().padding(top = top).navigationBarsPadding()) {
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Space.xxl),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                Modifier.rise(0).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Heading(facts.entry.landmark.name, style = LakbayType.titleXl, align = TextAlign.Center)
                Text(
                    "New medal. That’s ${facts.earned} of ${facts.shapes.size} collected.",
                    Modifier.padding(top = 6.dp),
                    style = LakbayType.lead,
                    color = colors.textSecondary,
                    textAlign = TextAlign.Center,
                )
            }
            ProgressMarkers(facts.shapes, facts.earned, Modifier.rise(1).padding(top = 16.dp))
            Row(
                Modifier
                    .rise(2)
                    .padding(top = 22.dp)
                    .fillMaxWidth()
                    .background(colors.surfaceCard, RoundedCornerShape(Corners.card))
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(
                    Modifier.size(43.dp, 48.dp).background(colors.accent, HexagonShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        facts.collector
                            .trim()
                            .take(1)
                            .uppercase(),
                        style = LakbayType.titleSm,
                        color = colors.textOnAccent,
                    )
                }
                Column {
                    Text(
                        facts.collector,
                        style = LakbayType.body.copy(fontWeight = FontWeight.Bold),
                        color = colors.textOnCard,
                    )
                    Text(facts.received, style = LakbayType.bodySmall, color = colors.textOnCardSecondary)
                }
            }
        }
        LakbayButton(
            "View medal case",
            onViewCase,
            Modifier.rise(3).fillMaxWidth().padding(horizontal = Space.xxl, vertical = Space.l),
            ready = ready,
        )
    }
}
