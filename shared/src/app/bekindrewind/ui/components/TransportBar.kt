package app.bekindrewind.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import app.bekindrewind.resources.Res
import app.bekindrewind.resources.action_fast_forward
import app.bekindrewind.resources.action_pause
import app.bekindrewind.resources.action_play
import app.bekindrewind.resources.action_rewind
import app.bekindrewind.resources.action_stop
import app.bekindrewind.ui.icons.Icons
import app.bekindrewind.ui.kit.Ground
import app.bekindrewind.ui.kit.RoundButton
import app.bekindrewind.ui.ktx.rememberLoopPhase
import app.bekindrewind.ui.theme.Ground
import app.bekindrewind.ui.theme.Motion
import app.bekindrewind.ui.theme.Theme
import app.bekindrewind.ui.theme.colors
import app.bekindrewind.ui.theme.offsetShadow
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.PI
import kotlin.math.sin

private const val PausedIconDimAlpha = 0.35f
private const val BlinkOnFraction = 0.5f

enum class TransportButton {
    Rewind,
    Stop,
    Play,
    Pause,
    FastForward,
    ;

    /** Rewind and fast forward search faster while they are held down (vcr-spec, picture search). */
    val holdable: Boolean
        get() = this == Rewind || this == FastForward
}

enum class TransportBarArrangement {
    /** The row under the deck on the portrait player. */
    Open,

    /** The same row with the smaller buttons of the landscape player. */
    Compact,

    /** The pill that floats over the picture in fullscreen. */
    Floating,
}

/**
 * The five transport buttons. The bar holds no deck state: it draws what it is given and reports
 * what was pressed.
 *
 * [active] is the button of the mode the deck is in. It stays down, and its icon moves while the
 * mode runs: the chevrons push in their direction while winding or searching, and the pause bars
 * blink. [pending] is a button the deck has not accepted yet, which stays down without moving.
 *
 * [onCommand] reports a tap. [onHold] reports the start and the end of a long press on a
 * [TransportButton.holdable] button, and a press that became a hold does not also report a tap.
 */
@Composable
fun TransportBar(
    onCommand: (TransportButton) -> Unit,
    modifier: Modifier = Modifier,
    arrangement: TransportBarArrangement = TransportBarArrangement.Open,
    active: TransportButton? = null,
    pending: TransportButton? = null,
    enabled: Boolean = true,
    onHold: (button: TransportButton, held: Boolean) -> Unit = { _, _ -> },
) {
    // The order follows the tape, which runs left to right in every language.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        when (arrangement) {
            TransportBarArrangement.Open, TransportBarArrangement.Compact ->
                Row(
                    modifier = modifier.padding(bottom = Theme.elevation.sm),
                    horizontalArrangement = SpreadApart(Theme.spacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TransportKeys(
                        compact = arrangement == TransportBarArrangement.Compact,
                        active = active,
                        pending = pending,
                        enabled = enabled,
                        onCommand = onCommand,
                        onHold = onHold,
                    )
                }

            TransportBarArrangement.Floating -> {
                val shape = Theme.shapes.pill
                val night = Ground.Night.colors
                Ground(
                    ground = Ground.Night,
                    modifier =
                        modifier
                            .offsetShadow(Theme.elevation.sm, shape, night.shadow)
                            .clip(shape)
                            .border(Theme.borders.regular, night.outline, shape),
                ) {
                    Row(
                        modifier =
                            Modifier
                                .padding(horizontal = Theme.spacing.md, vertical = Theme.spacing.xs)
                                .padding(bottom = Theme.elevation.sm),
                        horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TransportKeys(
                            compact = true,
                            active = active,
                            pending = pending,
                            enabled = enabled,
                            onCommand = onCommand,
                            onHold = onHold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TransportKeys(
    compact: Boolean,
    active: TransportButton?,
    pending: TransportButton?,
    enabled: Boolean,
    onCommand: (TransportButton) -> Unit,
    onHold: (TransportButton, Boolean) -> Unit,
) {
    TransportButton.entries.forEach { button ->
        TransportKey(
            button = button,
            compact = compact,
            active = button == active,
            latched = button == active || button == pending,
            enabled = enabled,
            onCommand = onCommand,
            onHold = onHold,
        )
    }
}

@Composable
private fun TransportKey(
    button: TransportButton,
    compact: Boolean,
    active: Boolean,
    latched: Boolean,
    enabled: Boolean,
    onCommand: (TransportButton) -> Unit,
    onHold: (TransportButton, Boolean) -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hold = remember { HoldTracker() }
    if (button.holdable) {
        HoldEffect(button, interactionSource, hold, onHold)
    }

    val sizes = Theme.sizes
    val play = button == TransportButton.Play
    RoundButton(
        icon = button.icon,
        contentDescription = stringResource(button.label),
        onClick = { if (!hold.consumeClick()) onCommand(button) },
        modifier = Modifier.semantics { selected = active },
        fill = button.fill,
        size =
            when {
                play && compact -> sizes.transportPlayCompact
                play -> sizes.transportPlay
                compact -> sizes.transportCompact
                else -> sizes.transport
            },
        iconSize =
            when {
                play && compact -> sizes.iconPlayCompact
                play -> sizes.iconLarge
                else -> sizes.iconMedium
            },
        enabled = enabled,
        latched = latched,
        iconModifier = if (active && enabled) runningIconMotion(button) else Modifier,
        interactionSource = interactionSource,
    )
}

private class HoldTracker {
    var holding = false
    var swallowsClick = false

    fun consumeClick(): Boolean = swallowsClick.also { swallowsClick = false }
}

/**
 * Reports a press that lasts as long as the platform's long press. The tap that ends such a press
 * still reaches the button's click, and its order against the release is not defined, so the
 * tracker swallows the next click until it arrives or the next press starts.
 */
@Composable
private fun HoldEffect(
    button: TransportButton,
    interactionSource: InteractionSource,
    hold: HoldTracker,
    onHold: (TransportButton, Boolean) -> Unit,
) {
    val holdTimeout = LocalViewConfiguration.current.longPressTimeoutMillis
    val report by rememberUpdatedState(onHold)

    LaunchedEffect(interactionSource, holdTimeout) {
        var timer: Job? = null
        interactionSource.interactions.collect { interaction ->
            when (interaction) {
                is PressInteraction.Press -> {
                    hold.swallowsClick = false
                    timer?.cancel()
                    timer =
                        launch {
                            delay(holdTimeout)
                            hold.swallowsClick = true
                            hold.holding = true
                            report(button, true)
                        }
                }

                is PressInteraction.Release, is PressInteraction.Cancel -> {
                    timer?.cancel()
                    if (hold.holding) {
                        hold.holding = false
                        report(button, false)
                    }
                }
            }
        }
    }
    DisposableEffect(button) {
        onDispose { if (hold.holding) report(button, false) }
    }
}

/**
 * How the icon of the running mode moves. The phase is read in the layer block, so a frame moves
 * the icon without recomposing the bar.
 */
@Composable
private fun runningIconMotion(button: TransportButton): Modifier =
    when (button) {
        TransportButton.Rewind -> pushingIcon(direction = -1f)
        TransportButton.FastForward -> pushingIcon(direction = 1f)
        TransportButton.Pause -> blinkingIcon()
        TransportButton.Play, TransportButton.Stop -> Modifier
    }

@Composable
private fun pushingIcon(direction: Float): Modifier {
    val phase by rememberLoopPhase(Motion.PushLoop, label = "TransportPush")
    val reach = Theme.spacing.xxs
    return Modifier.graphicsLayer {
        translationX = direction * reach.toPx() * sin(PI.toFloat() * phase)
    }
}

@Composable
private fun blinkingIcon(): Modifier {
    val phase by rememberLoopPhase(Motion.BlinkLoop, label = "TransportBlink")
    return Modifier.graphicsLayer {
        alpha = if (phase < BlinkOnFraction) 1f else PausedIconDimAlpha
    }
}

private val TransportButton.icon: ImageVector
    get() =
        when (this) {
            TransportButton.Rewind -> Icons.Rewind
            TransportButton.Stop -> Icons.Stop
            TransportButton.Play -> Icons.Play
            TransportButton.Pause -> Icons.Pause
            TransportButton.FastForward -> Icons.FastForward
        }

private val TransportButton.label: StringResource
    get() =
        when (this) {
            TransportButton.Rewind -> Res.string.action_rewind
            TransportButton.Stop -> Res.string.action_stop
            TransportButton.Play -> Res.string.action_play
            TransportButton.Pause -> Res.string.action_pause
            TransportButton.FastForward -> Res.string.action_fast_forward
        }

private val TransportButton.fill: Color
    @Composable get() =
        when (this) {
            TransportButton.Rewind, TransportButton.FastForward -> Theme.colors.secondary
            TransportButton.Play -> Theme.colors.highlight
            TransportButton.Stop, TransportButton.Pause -> Theme.colors.surface
        }

/**
 * Spreads the buttons across the width it is given, and asks for [spacing] between them when the
 * row is measured, so a row that wraps its content does not close the gaps.
 */
private data class SpreadApart(override val spacing: Dp) : Arrangement.Horizontal {
    override fun Density.arrange(
        totalSize: Int,
        sizes: IntArray,
        layoutDirection: LayoutDirection,
        outPositions: IntArray,
    ) {
        with(Arrangement.SpaceBetween) {
            arrange(totalSize, sizes, layoutDirection, outPositions)
        }
    }
}
