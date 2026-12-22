package ph.lakbay.medals.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import ph.lakbay.medals.ui.theme.Corners
import ph.lakbay.medals.ui.theme.LakbayTheme
import ph.lakbay.medals.ui.theme.LakbayType

/**
 * A text box with its label above (design section 5.2). [error] shows on a pink bar below it. [onLeave] runs when
 * the person moves off the field, which is when its error first appears.
 */
@Composable
fun LakbayTextField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    error: String? = null,
    marked: Boolean = error != null,
    password: Boolean = false,
    enabled: Boolean = true,
    keyboard: KeyboardType = if (password) KeyboardType.Password else KeyboardType.Text,
    ime: ImeAction = ImeAction.Next,
    onDone: () -> Unit = {},
    onLeave: () -> Unit = {},
    hint: String? = null,
) {
    val colors = LakbayTheme.colors
    var shown by rememberSaveable { mutableStateOf(false) }
    var hadFocus by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(Corners.field)
    val ring = colors.errorRing

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = LakbayType.fieldLabel, color = colors.textPrimary)
        if (hint != null) Text(hint, style = LakbayType.caption, color = colors.textSecondary)
        BasicTextField(
            value = value,
            onValueChange = onChange,
            enabled = enabled,
            singleLine = true,
            textStyle = LakbayType.label.copy(color = colors.textOnField),
            cursorBrush = SolidColor(colors.textOnField),
            visualTransformation =
                if (password &&
                    !shown
                ) {
                    PasswordVisualTransformation()
                } else {
                    VisualTransformation.None
                },
            keyboardOptions = KeyboardOptions(keyboardType = keyboard, imeAction = ime, autoCorrectEnabled = false),
            keyboardActions = KeyboardActions(onDone = { onDone() }),
            modifier =
                Modifier
                    .fillMaxWidth()
                    .onFocusChanged {
                        if (it.isFocused) {
                            hadFocus = true
                        } else if (hadFocus) {
                            hadFocus = false
                            onLeave()
                        }
                    }.semantics {
                        contentDescription = label
                        if (error != null) error(error)
                    },
            decorationBox = { inner ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .drawBehind {
                            if (marked && ring != null) {
                                val width = 4.dp.toPx()
                                drawRoundRect(
                                    ring,
                                    Offset(-width / 2, -width / 2),
                                    Size(size.width + width, size.height + width),
                                    CornerRadius(Corners.field.toPx() + width / 2),
                                    style = Stroke(width),
                                )
                            }
                        }.background(colors.surfaceField, shape)
                        .border(
                            if (marked) 3.dp else 2.dp,
                            if (marked) colors.borderError else colors.borderField,
                            shape,
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.weight(1f).padding(14.dp)) { inner() }
                    if (password) {
                        IconAction(
                            "eye",
                            if (shown) "Hide password" else "Show password",
                            { shown = !shown },
                            Modifier.padding(end = 2.dp),
                            color = colors.textSecondary,
                        )
                    }
                }
            },
        )
        error?.let { ErrorBar(it) }
    }
}

/** The pink bar under a field with a problem. It is announced at once. */
@Composable
fun ErrorBar(
    message: String,
    modifier: Modifier = Modifier,
) {
    val colors = LakbayTheme.colors
    Row(
        modifier
            .fillMaxWidth()
            .background(colors.errorBackground, RoundedCornerShape(8.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Assertive },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon("error-circle", colors.textError, size = 18.dp)
        Text(message, style = LakbayType.error, color = colors.textError)
    }
}

/** A larger pink box for a message about the whole form, such as a wrong password. */
@Composable
fun AlertBox(
    message: String,
    modifier: Modifier = Modifier,
) {
    val colors = LakbayTheme.colors
    Row(
        modifier
            .fillMaxWidth()
            .background(colors.alertBackground, RoundedCornerShape(Corners.field))
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Assertive },
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon("error-circle", colors.textOnAlert, Modifier.size(22.dp), size = 22.dp)
        Text(
            message,
            style = LakbayType.body.copy(lineHeight = LakbayType.label.lineHeight),
            color = colors.textOnAlert,
        )
    }
}
