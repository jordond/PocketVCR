package com.pocketvcr.ui.hardware.deck

import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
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
import com.pocketvcr.designsystem.icons.Icons
import com.pocketvcr.designsystem.kit.button.RoundButton
import com.pocketvcr.designsystem.kit.foundation.GroundSurface
import com.pocketvcr.designsystem.motion.rememberLoopPhase
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Motion
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.designsystem.theme.colors
import com.pocketvcr.designsystem.theme.offsetShadow
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.action_fast_forward
import com.pocketvcr.resources.action_pause
import com.pocketvcr.resources.action_play
import com.pocketvcr.resources.action_rewind
import com.pocketvcr.ui.TestTags
import com.pocketvcr.ui.hardware.KeyHoldEffect
import com.pocketvcr.ui.hardware.KeyHoldTracker
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.PI
import kotlin.math.sin

private const val PausedDimAlpha = 0.35f
private const val BlinkOnFraction = 0.5f

internal enum class TransportButton {
  Rewind,
  PlayPause,
  FastForward,
  ;

  /**
   * Searches faster while held down (docs/specs/vcr.md, picture search).
   */
  val holdable: Boolean
    get() = this == Rewind || this == FastForward
}

/**
 * Draws the transport buttons that float over the picture in fullscreen. [active] stays down and lit with its icon
 * moving, and [pending], not yet accepted by the deck, stays down and still. A press that became a hold reports to
 * [onHold] and not also to [onCommand].
 */
@Composable
internal fun TransportBar(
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
    GroundSurface(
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
  val hold = remember { KeyHoldTracker() }
  if (button.holdable) {
    KeyHoldEffect(interactionSource, hold) { held -> onHold(button, held) }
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
 * Moves the icon of the running mode. Reads the phase in the layer block, so a frame moves the icon without recomposing
 * its key.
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

/**
 * Gives the alpha of whatever blinks while the deck is paused. Call it while drawing.
 */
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

private class PreviewTransportBar(
  val active: TransportButton? = null,
  val pending: TransportButton? = null,
  val playing: Boolean = false,
  val enabled: Boolean = true,
)

private class TransportBarProvider : PreviewParameterProvider<PreviewTransportBar> {
  override val values =
    sequenceOf(
      PreviewTransportBar(),
      PreviewTransportBar(active = TransportButton.PlayPause, playing = true),
      PreviewTransportBar(active = TransportButton.PlayPause),
      PreviewTransportBar(active = TransportButton.Rewind),
      PreviewTransportBar(active = TransportButton.PlayPause, pending = TransportButton.FastForward, playing = true),
      PreviewTransportBar(enabled = false),
    )
}

@Preview(widthDp = PreviewSizes.PhoneSmallWidth)
@Composable
private fun TransportBarPreview(
  @PreviewParameter(TransportBarProvider::class) transport: PreviewTransportBar,
) {
  PreviewTheme(fillWindow = false) {
    TransportBar(
      onCommand = {},
      active = transport.active,
      pending = transport.pending,
      playing = transport.playing,
      enabled = transport.enabled,
    )
  }
}
