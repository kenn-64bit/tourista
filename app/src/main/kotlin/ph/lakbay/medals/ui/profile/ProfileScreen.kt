package ph.lakbay.medals.ui.profile

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ph.lakbay.core.api.ApiError
import ph.lakbay.core.api.ApiResult
import ph.lakbay.core.api.LakbayApi
import ph.lakbay.core.api.Profile
import ph.lakbay.core.auth.FormRules
import ph.lakbay.core.auth.plainMessage
import ph.lakbay.core.gallery.Gallery
import ph.lakbay.core.gallery.MedalEntry
import ph.lakbay.medals.LakbayApp
import ph.lakbay.medals.ui.MedalImage
import ph.lakbay.medals.ui.components.AlertBox
import ph.lakbay.medals.ui.components.ButtonKind
import ph.lakbay.medals.ui.components.Heading
import ph.lakbay.medals.ui.components.HexagonShape
import ph.lakbay.medals.ui.components.Icon
import ph.lakbay.medals.ui.components.IconAction
import ph.lakbay.medals.ui.components.LakbayButton
import ph.lakbay.medals.ui.components.LakbayDialog
import ph.lakbay.medals.ui.components.LakbayTextField
import ph.lakbay.medals.ui.components.LinkButton
import ph.lakbay.medals.ui.components.LocalLeaving
import ph.lakbay.medals.ui.components.PageTransition
import ph.lakbay.medals.ui.components.focusRing
import ph.lakbay.medals.ui.theme.LakbayTheme
import ph.lakbay.medals.ui.theme.LakbayType
import ph.lakbay.medals.ui.theme.Space

private const val LARGE_TEXT = 1.5f

/** What the person sees after leaving the profile, shown on the sign-in screen. */
const val NOTICE_SIGNED_OUT = "You are signed out."
const val NOTICE_DELETED = "Your account and all its medals were deleted."

private const val SHOWN_MEDALS = 3

private enum class Page { MAIN, OFFLINE, APPEARANCE }

/**
 * Profile (design section 8.5): who you are, your medals, the offline map, appearance, sign out and delete account,
 * and Manage landmarks for admins ([onManage]). [onLeft] gets the sentence to show on the sign-in screen.
 */
@Composable
fun ProfileScreen(
    api: LakbayApi,
    email: String,
    entries: List<MedalEntry>,
    onLeft: (String?) -> Unit,
    onManage: () -> Unit,
    onBack: () -> Unit,
    onMedals: () -> Unit,
) {
    var page by rememberSaveable { mutableStateOf(Page.MAIN) }
    var attempt by remember { mutableIntStateOf(0) }
    var profile by remember { mutableStateOf<Profile?>(null) }
    var problem by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(attempt) {
        when (val result = withContext(Dispatchers.IO) { api.profile() }) {
            is ApiResult.Ok -> {
                profile = result.value
                problem = null
            }

            is ApiResult.Failure -> {
                problem = result.error.plainMessage()
                // The session is gone (for example deleted elsewhere): go back to the sign-in screen.
                if (result.error == ApiError.NOT_SIGNED_IN) onLeft(null)
            }
        }
    }

    BackHandler(!LocalLeaving.current) { if (page == Page.MAIN) onBack() else page = Page.MAIN }
    PageTransition(page, depth = { if (it == Page.MAIN) 0 else 1 }) { shown ->
        when (shown) {
            Page.OFFLINE -> {
                OfflineMapPage { page = Page.MAIN }
            }

            Page.APPEARANCE -> {
                AppearancePage { page = Page.MAIN }
            }

            Page.MAIN -> {
                val colors = LakbayTheme.colors
                Box(Modifier.fillMaxSize().navigationBarsPadding()) {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        IconAction("back", "Back to map", onBack, Modifier.padding(start = Space.m, top = Space.xs))
                        Column(Modifier.fillMaxWidth().padding(horizontal = Space.xxl)) {
                            profile?.let {
                                Identity(it.displayName, email)
                                if (entries.isNotEmpty()) MedalsRow(entries, onMedals)
                            }
                            problem?.let {
                                AlertBox(it, Modifier.padding(top = Space.l))
                                if (profile == null) LinkButton("Try again", { attempt++ })
                            }
                            ProfileRow("Offline map") { page = Page.OFFLINE }
                            val appearance = (LocalContext.current.applicationContext as LakbayApp).appearance
                            ProfileRow("Appearance", value = appearance.mode.label) { page = Page.APPEARANCE }
                            if (profile?.isAdmin == true) ProfileRow("Manage landmarks", onClick = onManage)
                        }
                        Column(Modifier.fillMaxWidth().padding(horizontal = Space.xxl, vertical = Space.xxxl)) {
                            LakbayButton(
                                "Sign out",
                                {
                                    busy = true
                                    scope.launch {
                                        withContext(Dispatchers.IO) { api.signOut() }
                                        busy = false
                                        onLeft(NOTICE_SIGNED_OUT)
                                    }
                                },
                                Modifier.fillMaxWidth(),
                                kind = ButtonKind.SECOND,
                                ready = !busy,
                            )
                            // Deleting asks for the username, so it waits for the profile.
                            if (profile != null) {
                                // Well apart from Sign out, so one is not tapped for the other.
                                Box(Modifier.height(48.dp))
                                LinkButton(
                                    "Delete account",
                                    { confirmDelete = true },
                                    Modifier.fillMaxWidth(),
                                    color = LakbayTheme.colors.textDanger,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    val current = profile
    if (confirmDelete && current != null) {
        DeleteDialog(
            name = current.displayName,
            // No count while the list is not there: it would claim there is nothing to lose.
            medals = entries.takeIf { it.isNotEmpty() }?.let { Gallery.progress(it).earned },
            busy = busy,
            onClose = { if (!busy) confirmDelete = false },
        ) {
            busy = true
            scope.launch {
                val result = withContext(Dispatchers.IO) { api.deleteAccount() }
                busy = false
                confirmDelete = false
                when (result) {
                    is ApiResult.Ok -> onLeft(NOTICE_DELETED)
                    is ApiResult.Failure -> problem = result.error.plainMessage()
                }
            }
        }
    }
}

/** The person's initials in a hexagon, their name and their email. */
@Composable
private fun Identity(
    name: String,
    email: String,
) {
    val colors = LakbayTheme.colors
    val initials =
        name
            .split(' ')
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.take(1).uppercase() }
    Row(
        Modifier.padding(top = Space.m),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.l),
    ) {
        Box(Modifier.size(65.dp, 72.dp).background(colors.accent, HexagonShape), contentAlignment = Alignment.Center) {
            Text(initials, style = LakbayType.titleMd, color = colors.textOnAccent)
        }
        Column(Modifier.weight(1f)) {
            Heading(name, style = LakbayType.titleMd.copy(fontSize = 28.sp, lineHeight = 33.sp))
            Text(email, style = LakbayType.body, color = colors.textSecondary)
        }
    }
}

/** The newest medals and the count. It opens the Medals screen. */
@Composable
private fun MedalsRow(
    entries: List<MedalEntry>,
    onClick: () -> Unit,
) {
    val progress = Gallery.progress(entries)
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = Space.xl, bottom = Space.xl)
            .heightIn(min = 58.dp)
            .focusRing()
            .clickable(role = Role.Button, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.s),
    ) {
        for (entry in Gallery.medalCase(entries).take(SHOWN_MEDALS)) {
            MedalImage(entry.id, Modifier.size(56.dp), maxPx = 160, rim = 3.dp)
        }
        Text(
            "${progress.earned} of ${progress.total} medals",
            Modifier.padding(start = if (progress.earned > 0) Space.m else 0.dp),
            style = LakbayType.label,
            color = LakbayTheme.colors.textPrimary,
        )
    }
}

@Composable
private fun ProfileRow(
    title: String,
    value: String? = null,
    onClick: () -> Unit,
) {
    val colors = LakbayTheme.colors
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 63.dp)
                .focusRing()
                .clickable(role = Role.Button, onClick = onClick),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Space.m),
        ) {
            // At large text sizes the value goes under the title, or the two squeeze each other.
            val stacked = LocalDensity.current.fontScale >= LARGE_TEXT
            Column(Modifier.weight(1f).padding(vertical = if (stacked) Space.s else 0.dp)) {
                Text(title, style = LakbayType.body, color = colors.textPrimary)
                if (stacked && value != null) Text(value, style = LakbayType.body, color = colors.textSecondary)
            }
            if (!stacked && value != null) Text(value, style = LakbayType.body, color = colors.textSecondary)
            Icon("chevron-right", colors.textSecondary, size = 20.dp)
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(colors.divider))
    }
}

/** Deleting needs the username typed, so it cannot happen by accident (design section 6.3). */
@Composable
private fun DeleteDialog(
    name: String,
    medals: Int?,
    busy: Boolean,
    onClose: () -> Unit,
    onDelete: () -> Unit,
) {
    var typed by rememberSaveable { mutableStateOf("") }
    var left by rememberSaveable { mutableStateOf(false) }
    val matches = FormRules.sameName(typed, name)
    LakbayDialog(onClose = onClose) {
        Heading("Delete your account?", Modifier.padding(end = 48.dp), style = LakbayType.titleMd)
        val removed =
            when (medals) {
                null -> "medals"
                1 -> "1 medal"
                else -> "$medals medals"
            }
        Text(
            "Your profile and $removed will be removed. This can’t be undone.",
            Modifier.padding(top = Space.s, bottom = Space.xl),
            style = LakbayType.body,
            color = LakbayTheme.colors.textSecondary,
        )
        LakbayTextField(
            "Type 'username' to confirm",
            typed,
            {
                typed = it
                left = false
            },
            error = "That doesn’t match your username".takeIf { left && !matches && typed.isNotEmpty() },
            hint = "Your username is $name",
            onDone = { left = true },
            onLeave = { left = true },
        )
        LakbayButton(
            "Delete account",
            onDelete,
            Modifier.fillMaxWidth().padding(top = Space.xl),
            kind = ButtonKind.DELETE,
            ready = matches,
            loading = busy,
        )
    }
}
