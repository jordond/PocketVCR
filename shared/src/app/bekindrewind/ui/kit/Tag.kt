package app.bekindrewind.ui.kit

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import app.bekindrewind.ui.theme.Theme
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Composable
fun Tag(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Theme.colors.highlight,
    contentColor: Color = Theme.colors.contentFor(color),
    tiltDegrees: Float = 0f,
) {
    val shape = Theme.shapes.xs
    Box(
        modifier =
            modifier
                .rotate(tiltDegrees)
                .background(color, shape)
                .border(Theme.borders.thin, Theme.colors.outline, shape)
                .padding(horizontal = Theme.spacing.xs, vertical = Theme.spacing.xxs),
    ) {
        Text(text, color = contentColor, style = Theme.typography.tag, maxLines = 1)
    }
}

@Composable
fun Tag(
    text: StringResource,
    modifier: Modifier = Modifier,
    color: Color = Theme.colors.highlight,
    contentColor: Color = Theme.colors.contentFor(color),
    tiltDegrees: Float = 0f,
) = Tag(
    text = stringResource(text),
    modifier = modifier,
    color = color,
    contentColor = contentColor,
    tiltDegrees = tiltDegrees,
)
