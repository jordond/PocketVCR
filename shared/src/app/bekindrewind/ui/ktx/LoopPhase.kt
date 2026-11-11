package app.bekindrewind.ui.ktx

import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import app.bekindrewind.ui.locals.LocalMotionFrozen

/**
 * The position within an endless cycle, from 0 to 1. This is the only place an endless animation
 * may start: with [LocalMotionFrozen] set it holds [frozenPhase] and never produces a frame,
 * and otherwise it follows the frame clock, which the platform stops while the app is in the
 * background.
 */
@Composable
fun rememberLoopPhase(
    durationMillis: Int,
    label: String,
    easing: Easing = LinearEasing,
    frozenPhase: Float = 0f,
): State<Float> {
    if (LocalMotionFrozen.current) {
        return remember(frozenPhase) { mutableFloatStateOf(frozenPhase) }
    }
    return rememberInfiniteTransition(label = label).animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(durationMillis, easing = easing)),
        label = label,
    )
}
