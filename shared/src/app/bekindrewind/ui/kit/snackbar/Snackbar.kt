package app.bekindrewind.ui.kit.snackbar

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import app.bekindrewind.ui.kit.Text
import app.bekindrewind.ui.theme.Theme
import app.bekindrewind.ui.theme.offsetShadow

private const val MessageMaxLines = 2

@Composable
fun Snackbar(
    message: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: () -> Unit = {},
) {
    val colors = Theme.colors
    val shape = Theme.shapes.xs
    val actionShape = Theme.shapes.pill

    Row(
        modifier =
            modifier
                .widthIn(max = Theme.sizes.snackbarMaxWidth)
                .heightIn(min = Theme.sizes.controlMedium)
                .offsetShadow(Theme.elevation.sm, shape, colors.shadow)
                .clip(shape)
                .background(colors.highlight, shape)
                .border(Theme.borders.regular, colors.outline, shape)
                .padding(horizontal = Theme.spacing.md, vertical = Theme.spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = message,
            modifier = Modifier.weight(1f, fill = false),
            color = colors.onHighlight,
            style = Theme.typography.label,
            overflow = TextOverflow.Ellipsis,
            maxLines = MessageMaxLines,
        )
        if (actionLabel != null) {
            Box(
                modifier =
                    Modifier
                        .clip(actionShape)
                        .clickable(role = Role.Button, onClick = onAction)
                        .border(Theme.borders.thin, colors.onHighlight, actionShape)
                        .padding(horizontal = Theme.spacing.sm, vertical = Theme.spacing.xxs),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = actionLabel,
                    color = colors.onHighlight,
                    style = Theme.typography.tag,
                    maxLines = 1,
                )
            }
        }
    }
}
