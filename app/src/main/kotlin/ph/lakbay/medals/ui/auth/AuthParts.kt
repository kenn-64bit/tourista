package ph.lakbay.medals.ui.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import ph.lakbay.medals.ui.components.IconAction
import ph.lakbay.medals.ui.components.LinkButton
import ph.lakbay.medals.ui.components.SvgArt
import ph.lakbay.medals.ui.theme.LakbayTheme
import ph.lakbay.medals.ui.theme.LakbayType
import ph.lakbay.medals.ui.theme.Space

/**
 * A sign-in page: an optional full-width [hero], then the form, with the back arrow over the top left. It scrolls
 * when the text is large or the keyboard is up.
 */
@Composable
fun AuthPage(
    onBack: (() -> Unit)?,
    hero: @Composable () -> Unit = {},
    content: @Composable () -> Unit,
) {
    Box(Modifier.fillMaxSize().imePadding()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            hero()
            Column(
                Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = Space.formMargin),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                content()
                Box(Modifier.padding(bottom = Space.s))
            }
        }
        // Keeps the status bar clear when the form has scrolled up under the keyboard.
        Box(
            Modifier
                .fillMaxWidth()
                .windowInsetsTopHeight(
                    WindowInsets.statusBars,
                ).background(LakbayTheme.colors.background),
        )
        if (onBack != null) {
            IconAction("back", "Back", onBack, Modifier.statusBarsPadding().padding(start = Space.m, top = Space.xs))
        }
    }
}

/** "Have an account? Sign in": a sentence with a bold link. */
@Composable
fun SwitchLine(
    text: String,
    link: String,
    onClick: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, style = LakbayType.body, color = LakbayTheme.colors.textSecondary)
        LinkButton(
            link,
            onClick,
            style = LakbayType.body.copy(fontWeight = FontWeight.Bold, textDecoration = TextDecoration.Underline),
        )
    }
}

/** One of the two new-password rules, with its empty, met or missing mark. */
@Composable
fun PasswordRule(
    text: String,
    met: Boolean,
    missing: Boolean,
) {
    val colors = LakbayTheme.colors
    val color =
        when {
            met -> colors.textLink
            missing -> colors.textDanger
            else -> colors.textSecondary
        }
    val shown = if (missing && !met) "$text, still missing" else text
    val spoken = if (met) "$text, done" else shown
    Row(
        Modifier.semantics(mergeDescendants = true) { contentDescription = spoken },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val art =
            if (met) {
                "icons/rule-met"
            } else if (missing) {
                "icons/rule-missing"
            } else {
                "icons/rule-empty"
            }
        SvgArt(art, 18.dp, Modifier.offset(y = 1.dp), tint = color, hole = colors.background)
        Text(shown, style = LakbayType.caption, color = color)
    }
}
