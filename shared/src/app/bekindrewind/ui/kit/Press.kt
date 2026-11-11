package app.bekindrewind.ui.kit

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import app.bekindrewind.ui.theme.Motion
import app.bekindrewind.ui.theme.ShadowCast
import app.bekindrewind.ui.theme.offsetShadow

@Composable
internal fun rememberPressProgress(
    interactionSource: InteractionSource,
    latched: Boolean = false,
): State<Float> {
    val touched by interactionSource.collectIsPressedAsState()
    val pressed = touched || latched
    return animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec =
            if (pressed) tween(Motion.Fast, easing = Motion.EaseOut) else Motion.Pop,
        label = "PressProgress",
    )
}

/**
 * The shadow stays where it is and the face travels onto it, so the shadow is covered rather than
 * redrawn: the face must be opaque for the press to read.
 */
internal fun Modifier.pressIntoShadow(
    progress: State<Float>,
    elevation: Dp,
    shape: Shape,
    shadowColor: Color,
    cast: ShadowCast,
): Modifier =
    offsetShadow(elevation, shape, shadowColor, cast).graphicsLayer {
        val travel = elevation.toPx() * progress.value
        translationX = if (cast == ShadowCast.Diagonal) travel else 0f
        translationY = travel
    }
