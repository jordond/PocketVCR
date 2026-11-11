package app.bekindrewind.ui.kit

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.util.lerp
import app.bekindrewind.ui.locals.LocalMotionFrozen
import app.bekindrewind.ui.theme.Motion
import app.bekindrewind.ui.theme.Theme

private const val ArrivalScale = 0.6f
private const val RestingTiltDegrees = -8f
private const val MaxLines = 3

@Composable
fun Sticker(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Theme.colors.highlight,
    contentColor: Color = Theme.colors.contentFor(color),
    tiltDegrees: Float = RestingTiltDegrees,
) {
    val frozen = LocalMotionFrozen.current
    val arrival = remember { Animatable(if (frozen) 1f else 0f) }
    LaunchedEffect(arrival) { arrival.animateTo(1f, Motion.Pop) }

    val shape = Theme.shapes.circle
    Box(
        modifier =
            modifier
                .size(Theme.sizes.sticker)
                .graphicsLayer {
                    val scale = lerp(ArrivalScale, 1f, arrival.value)
                    scaleX = scale
                    scaleY = scale
                    rotationZ = tiltDegrees * arrival.value
                }.background(color, shape)
                .border(Theme.borders.regular, Theme.colors.outline, shape)
                .padding(Theme.spacing.xs),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = contentColor,
            style = Theme.typography.tag,
            textAlign = TextAlign.Center,
            maxLines = MaxLines,
        )
    }
}
