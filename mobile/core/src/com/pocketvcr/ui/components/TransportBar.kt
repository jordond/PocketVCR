package com.pocketvcr.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.LayoutDirection
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.action_fast_forward
import com.pocketvcr.resources.action_pause
import com.pocketvcr.resources.action_play
import com.pocketvcr.resources.action_rewind
import com.pocketvcr.ui.TestTags
import com.pocketvcr.ui.icons.Icons
import com.pocketvcr.ui.kit.Ground
import com.pocketvcr.ui.kit.RoundButton
import com.pocketvcr.ui.ktx.rememberLoopPhase
import com.pocketvcr.ui.theme.Ground
import com.pocketvcr.ui.theme.Motion
import com.pocketvcr.ui.theme.Theme
import com.pocketvcr.ui.theme.colors
import com.pocketvcr.ui.theme.offsetShadow
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.PI
import kotlin.math.sin

private const val PausedDimAlpha = 0.35f
private const val BlinkOnFraction = 0.5f

/** The transport keys, in the order of the tape: there is no stop key, and play and pause are one. */
enum class TransportButton {
  Rewind,
  PlayPause,
  FastForward,
  ;

  /** Rewind and fast forward search faster while they are held down (vcr-spec, picture search). */
  val holdable: Boolean
    get() = this == Rewind || this == FastForward
}

/**
 * The three transport buttons in the pill that floats over the picture in fullscreen. The bar
 * holds no deck state: it draws what it is given and reports what was pressed.
 *
 * [active] is the button of the mode the deck is in. It stays down and lit, and its icon moves while
 * the mode runs: the chevrons push in their direction while winding or searching, and the play
 * mark blinks while the deck is paused. [pending] is a button the deck has not accepted yet, which
 * stays down without moving. [playing] turns the play button into pause.
 *
 * [trailing] is whatever follows the three buttons in the pill, set apart from them.
 * [onCommand] reports a tap. [onHold] reports the start and the end of a long press on a
 * [TransportButton.holdable] button, and a press that became a hold does not also report a tap.
 */
@Composable
fun TransportBar(
  onCommand: (TransportButton) -> Unit,
  modifier: Modifier = Modifier,
  active: TransportButton? = null,
  pending: TransportButton? = null,
  playing: Boolean = false,
  enabled: Boolean = true,
  onHold: (button: TransportButton, held: Boolean) -> Unit = { _, _ -> },
  trailing: (@Composable RowScope.() -> Unit)? = null,
) {
  val shape = Theme.shapes.pill
  val night = Ground.Night.colors
  // The order follows the tape, which runs left to right in every language.
  CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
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
        TransportButton.entries.forEach { button ->
          TransportKey(
            button = button,
            active = button == active,
            latched = button == active || button == pending,
            playing = playing,
            enabled = enabled,
            onCommand = onCommand,
            onHold = onHold,
          )
        }
        trailing?.invoke(this)
      }
    }
  }
}

@Composable
private fun TransportKey(
  button: TransportButton,
  active: Boolean,
  latched: Boolean,
  playing: Boolean,
  enabled: Boolean,
  onCommand: (TransportButton) -> Unit,
  onHold: (TransportButton, Boolean) -> Unit,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val hold = remember { HoldTracker() }
  if (button.holdable) {
    HoldEffect(interactionSource, hold) { held -> onHold(button, held) }
  }

  val sizes = Theme.sizes
  val main = button == TransportButton.PlayPause
  RoundButton(
    icon = button.icon(playing),
    contentDescription = stringResource(button.label(playing)),
    onClick = { if (!hold.consumeClick()) onCommand(button) },
    modifier = Modifier.testTag(button.testTag).semantics { selected = active },
    fill = button.fill,
    size = if (main) sizes.transportPlay else sizes.transport,
    iconSize = if (main) sizes.iconPlay else sizes.iconMedium,
    enabled = enabled,
    latched = latched,
    lit = active,
    iconModifier = if (active && enabled) runningIconMotion(button, playing) else Modifier,
    interactionSource = interactionSource,
  )
}

/**
 * How the icon of the running mode moves. The phase is read in the layer block, so a frame moves
 * the icon without recomposing its key.
 */
@Composable
internal fun runningIconMotion(
  button: TransportButton,
  playing: Boolean,
): Modifier =
  when (button) {
    TransportButton.Rewind -> pushingIcon(direction = -1f)
    TransportButton.FastForward -> pushingIcon(direction = 1f)
    TransportButton.PlayPause -> if (playing) Modifier else blinkingIcon()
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
  val blink = rememberPausedBlink()
  return Modifier.graphicsLayer { alpha = blink() }
}

/** The alpha of whatever blinks while the deck is paused. Call it while drawing. */
@Composable
internal fun rememberPausedBlink(): () -> Float {
  val phase = rememberLoopPhase(Motion.BlinkLoop, label = "TransportBlink")
  return remember(phase) { { if (phase.value < BlinkOnFraction) 1f else PausedDimAlpha } }
}

internal fun TransportButton.icon(playing: Boolean): ImageVector =
  when (this) {
    TransportButton.Rewind -> Icons.Rewind
    TransportButton.PlayPause -> if (playing) Icons.Pause else Icons.Play
    TransportButton.FastForward -> Icons.FastForward
  }

internal fun TransportButton.label(playing: Boolean): StringResource =
  when (this) {
    TransportButton.Rewind -> Res.string.action_rewind
    TransportButton.PlayPause -> if (playing) Res.string.action_pause else Res.string.action_play
    TransportButton.FastForward -> Res.string.action_fast_forward
  }

internal val TransportButton.testTag: String
  get() =
    when (this) {
      TransportButton.Rewind -> TestTags.TransportRewind
      TransportButton.PlayPause -> TestTags.TransportPlay
      TransportButton.FastForward -> TestTags.TransportFastForward
    }

private val TransportButton.fill: Color
  @Composable get() =
    when (this) {
      TransportButton.Rewind, TransportButton.FastForward -> Theme.colors.secondary
      TransportButton.PlayPause -> Theme.colors.highlight
    }

private class PreviewTransport(
  val active: TransportButton? = null,
  val pending: TransportButton? = null,
  val playing: Boolean = false,
  val enabled: Boolean = true,
)

private class TransportProvider : PreviewParameterProvider<PreviewTransport> {
  override val values =
    sequenceOf(
      PreviewTransport(),
      PreviewTransport(active = TransportButton.PlayPause, playing = true),
      PreviewTransport(active = TransportButton.PlayPause),
      PreviewTransport(active = TransportButton.Rewind),
      PreviewTransport(active = TransportButton.PlayPause, pending = TransportButton.FastForward, playing = true),
      PreviewTransport(enabled = false),
    )
}

@Preview
@Composable
private fun TransportBarPreview(
  @PreviewParameter(TransportProvider::class) transport: PreviewTransport,
) {
  Theme {
    Box(Modifier.background(Theme.colors.ground).padding(Theme.spacing.md)) {
      TransportBar(
        onCommand = {},
        active = transport.active,
        pending = transport.pending,
        playing = transport.playing,
        enabled = transport.enabled,
      )
    }
  }
}
