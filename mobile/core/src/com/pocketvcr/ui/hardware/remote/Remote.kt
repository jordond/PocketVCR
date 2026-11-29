package com.pocketvcr.ui.hardware.remote

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.Constraints
import com.pocketvcr.core.model.look.TapeSpeed
import com.pocketvcr.core.model.settings.DeckStyle
import com.pocketvcr.designsystem.icons.Icons
import com.pocketvcr.designsystem.kit.button.Icon
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.action_remote_close
import com.pocketvcr.resources.hardware_brand
import com.pocketvcr.resources.picture_tracking
import com.pocketvcr.resources.picture_wear
import com.pocketvcr.resources.remote_description
import com.pocketvcr.resources.remote_tracking_down
import com.pocketvcr.resources.remote_tracking_up
import com.pocketvcr.resources.remote_wear_less
import com.pocketvcr.resources.remote_wear_more
import com.pocketvcr.ui.hardware.HardwareColors
import com.pocketvcr.ui.hardware.LocalHardwareSet
import com.pocketvcr.ui.hardware.LocalKeySkin
import com.pocketvcr.ui.hardware.hardware
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

private const val LedFlashMillis = 240
private const val LedHold = 0.65f
private const val SpeedKeysShare = 3f

/**
 * Draws the deck's remote. Its display names the control touched last and its value, and its light flashes on every
 * press, also on one that changes nothing.
 */
@Composable
internal fun Remote(
  controls: RemoteControls,
  modifier: Modifier = Modifier,
) {
  val skin = LocalHardwareSet.current.remote
  val shape = skin.shape ?: Theme.shapes.lg
  val description = stringResource(Res.string.remote_description)
  var touched by remember { mutableStateOf(RemoteControl.Tracking) }
  val flash = remember { Animatable(1f) }
  val scope = rememberCoroutineScope()
  val press = { control: RemoteControl ->
    touched = control
    scope.launch {
      flash.snapTo(0f)
      flash.animateTo(1f, tween(LedFlashMillis, easing = LinearEasing))
    }
    Unit
  }
  val inset = Theme.spacing.md
  val bevel = Theme.borders.thin
  val bevelInset = Theme.spacing.xl
  val base = skin.base
  val baseDepth = Theme.sizes.remoteBase

  Column(
    modifier =
      modifier
        .widthIn(max = Theme.sizes.remoteWidth)
        .background(skin.body, shape)
        .border(Theme.borders.regular, skin.outline, shape)
        .then(if (base != null) Modifier.clip(shape) else Modifier)
        .drawBehind {
          if (base != null) drawRect(base, topLeft = Offset(0f, size.height - baseDepth.toPx()))
          val corner = bevelInset.toPx()
          drawLine(
            color = skin.detail,
            start = Offset(corner, bevel.toPx() * 2),
            end = Offset(size.width - corner, bevel.toPx() * 2),
            strokeWidth = bevel.toPx() / 2,
            cap = StrokeCap.Round,
          )
        }.padding(horizontal = inset, vertical = Theme.spacing.sm)
        .then(if (base != null) Modifier.padding(bottom = baseDepth) else Modifier)
        .semantics { contentDescription = description },
    verticalArrangement = Arrangement.spacedBy(if (base != null) Theme.spacing.xxs else Theme.spacing.xs),
  ) {
    CompositionLocalProvider(LocalKeySkin provides skin.keys) {
      Emitter(flash = { flash.value }, onPutAway = controls.onPutAway)
      RemoteLcd(touched, controls)
      RemoteStepRow(
        label = Res.string.picture_tracking,
        less = Res.string.remote_tracking_down,
        more = Res.string.remote_tracking_up,
        enabled = controls.enabled,
        onStep = { up ->
          press(RemoteControl.Tracking)
          controls.onTracking(RemoteSteps.stepTracking(controls.tracking, up))
        },
      ) {
        TrackingMeter(RemoteSteps.trackingPosition(controls.tracking))
      }
      if (skin.wearFader) {
        WearFader(
          wear = controls.wear,
          enabled = controls.enabled,
          onMove = { wear ->
            press(RemoteControl.Wear)
            controls.onWear(wear)
          },
        )
      } else {
        RemoteStepRow(
          label = Res.string.picture_wear,
          less = Res.string.remote_wear_less,
          more = Res.string.remote_wear_more,
          enabled = controls.enabled,
          onStep = { up ->
            press(RemoteControl.Wear)
            controls.onWear(RemoteSteps.stepWear(controls.wear, up))
          },
        ) {
          WearMeter(RemoteSteps.wearPosition(controls.wear))
        }
      }
      Row(horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm)) {
        RemoteSpeedKeys(controls, Modifier.weight(SpeedKeysShare)) { speed ->
          press(RemoteControl.Speed)
          controls.onTapeSpeed(speed)
        }
        if (skin.stampKey) {
          RemoteStampKey(controls, Modifier.weight(1f)) {
            press(RemoteControl.Stamp)
            controls.onDateStamp(!controls.dateStamp)
          }
        }
        RemoteDisplayKey(controls, Modifier.weight(1f)) {
          press(RemoteControl.Display)
          controls.onDisplay()
        }
        RemoteZoomKey(
          controls = controls,
          modifier = Modifier.weight(1f),
          onDead = { press(RemoteControl.Zoom) },
        ) {
          press(RemoteControl.Zoom)
          controls.onZoom()
        }
      }
      RemoteFoot(
        controls = controls,
        onIndexDead = { press(RemoteControl.Index) },
        onIndex = { forward ->
          press(RemoteControl.Index)
          if (forward) controls.onIndexForward() else controls.onIndexBack()
        },
        onReset = {
          press(RemoteControl.Tracking)
          controls.onReset()
        },
      )
    }
  }
}

@Composable
private fun Emitter(
  flash: () -> Float,
  onPutAway: (() -> Unit)?,
) {
  val skin = LocalHardwareSet.current.remote
  Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
    Text(
      text = Res.string.hardware_brand,
      color = skin.print,
      style = Theme.typography.caption,
      maxLines = 1,
      modifier = Modifier.align(Alignment.CenterStart),
    )
    Row(
      horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Spacer(Modifier.size(Theme.sizes.deckLight))
      Spacer(
        Modifier
          .size(Theme.sizes.remoteWindowWidth, Theme.spacing.xs)
          .background(HardwareColors.slot, Theme.shapes.pill),
      )
      Spacer(
        Modifier.size(Theme.sizes.deckLight).drawBehind {
          val fade = ((flash() - LedHold) / (1f - LedHold)).coerceIn(0f, 1f)
          drawCircle(lerp(skin.led, skin.detail, fade))
        },
      )
    }
    if (onPutAway != null) PutAwayMark(onPutAway, Modifier.align(Alignment.CenterEnd))
  }
}

// Printed on the body and not a key, so the top row stays shallow. A finger still has the minimum touch target.
@Composable
private fun PutAwayMark(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val skin = LocalHardwareSet.current.remote
  val interactionSource = remember { MutableInteractionSource() }
  val focused by interactionSource.collectIsFocusedAsState()
  val mark = Theme.sizes.iconMedium
  val target = Theme.sizes.touchTarget
  Box(
    modifier =
      modifier
        .layout { measurable, _ ->
          val placeable = measurable.measure(Constraints.fixed(target.roundToPx(), target.roundToPx()))
          val size = mark.roundToPx()
          layout(size, size) { placeable.place((size - placeable.width) / 2, (size - placeable.height) / 2) }
        }.clickable(
          interactionSource = interactionSource,
          indication = null,
          role = Role.Button,
          onClick = onClick,
        ),
    contentAlignment = Alignment.Center,
  ) {
    Box(
      modifier =
        Modifier
          .size(mark)
          .then(
            if (focused) {
              Modifier.border(
                Theme.borders.regular,
                Theme.colors.focusRing,
                Theme.shapes.pill,
              )
            } else {
              Modifier
            },
          ),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        icon = Icons.Close,
        contentDescription = stringResource(Res.string.action_remote_close),
        tint = skin.print,
        size = Theme.sizes.iconSmall,
      )
    }
  }
}

private class PreviewRemote(
  val style: DeckStyle,
  val indexLive: Boolean = true,
  val zoomLive: Boolean = true,
  val putAway: Boolean = false,
)

private class RemoteProvider : PreviewParameterProvider<PreviewRemote> {
  override val values =
    DeckStyle.entries.asSequence().flatMap { style ->
      sequenceOf(PreviewRemote(style), PreviewRemote(style, indexLive = false))
    } +
      sequenceOf(
        PreviewRemote(DeckStyle.Rental, zoomLive = false),
        PreviewRemote(DeckStyle.Rental, putAway = true),
      )
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun RemotePreview(
  @PreviewParameter(RemoteProvider::class) remote: PreviewRemote,
) {
  PreviewTheme(fillWindow = false) { PreviewRemoteView(remote, Modifier.width(Theme.sizes.remoteWidth)) }
}

@Preview(widthDp = PreviewSizes.PhoneSmallWidth)
@Composable
private fun RemotePhoneSmallPreview(
  @PreviewParameter(RemoteProvider::class) remote: PreviewRemote,
) {
  PreviewTheme { PreviewRemoteView(remote, Modifier.padding(horizontal = Theme.spacing.screenSide)) }
}

@LargeTextPreview
@Composable
private fun RemoteLargeTextPreview(
  @PreviewParameter(RemoteProvider::class) remote: PreviewRemote,
) {
  PreviewTheme { PreviewRemoteView(remote, Modifier.padding(horizontal = Theme.spacing.screenSide)) }
}

@Composable
private fun PreviewRemoteView(
  remote: PreviewRemote,
  modifier: Modifier,
) {
  CompositionLocalProvider(LocalHardwareSet provides remote.style.hardware) {
    Remote(
      controls =
        RemoteControls(
          tracking = 0f,
          wear = 0.7f,
          tapeSpeed = TapeSpeed.SP,
          onTracking = {},
          onWear = {},
          onTapeSpeed = {},
          onReset = {},
          onIndexBack = {},
          onIndexForward = {},
          indexNumber = 3,
          indexLive = remote.indexLive,
          zoomLive = remote.zoomLive,
          onPutAway = if (remote.putAway) ({}) else null,
        ),
      modifier = modifier,
    )
  }
}
