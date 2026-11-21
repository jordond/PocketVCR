package com.pocketvcr.ui.components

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
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.Dp
import com.pocketvcr.core.domain.look.TapeSpeed
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.action_remote_close
import com.pocketvcr.resources.action_zoom
import com.pocketvcr.resources.action_zoom_dead
import com.pocketvcr.resources.hardware_brand
import com.pocketvcr.resources.picture_tape_speed
import com.pocketvcr.resources.picture_tracking
import com.pocketvcr.resources.picture_wear
import com.pocketvcr.resources.remote_date_description
import com.pocketvcr.resources.remote_date_key
import com.pocketvcr.resources.remote_date_label
import com.pocketvcr.resources.remote_description
import com.pocketvcr.resources.remote_display_description
import com.pocketvcr.resources.remote_display_key
import com.pocketvcr.resources.remote_display_label
import com.pocketvcr.resources.remote_lcd_date
import com.pocketvcr.resources.remote_lcd_display
import com.pocketvcr.resources.remote_lcd_index
import com.pocketvcr.resources.remote_lcd_index_none
import com.pocketvcr.resources.remote_lcd_off
import com.pocketvcr.resources.remote_lcd_on
import com.pocketvcr.resources.remote_lcd_speed
import com.pocketvcr.resources.remote_lcd_tracking
import com.pocketvcr.resources.remote_lcd_wear
import com.pocketvcr.resources.remote_lcd_zoom
import com.pocketvcr.resources.remote_lcd_zoom_none
import com.pocketvcr.resources.remote_tracking_down
import com.pocketvcr.resources.remote_tracking_up
import com.pocketvcr.resources.remote_wear_less
import com.pocketvcr.resources.remote_wear_more
import com.pocketvcr.resources.remote_wear_value
import com.pocketvcr.resources.remote_zoom
import com.pocketvcr.ui.icons.Icons
import com.pocketvcr.ui.kit.Icon
import com.pocketvcr.ui.kit.Text
import com.pocketvcr.ui.theme.Theme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

private const val LedFlashMillis = 240
private const val LedHold = 0.65f
private const val RepeatMillis = 120L
private const val Percent = 100
private const val TallMeter = 1.5f
private const val SpeedKeysShare = 3f

/**
 * The positions the remote's keys step tracking and wear through. One press moves one
 * segment of the meter. A value saved between two positions shows the nearest segment, and the
 * first press moves it to the next position in the key's direction.
 */
internal object RemoteSteps {
  const val TrackingPositions = 9
  const val WearPositions = 11
  private const val TrackingLowest = -1f
  private const val TrackingSpan = 2f
  private const val Slack = 0.001f

  /** Which of the nine tracking positions [tracking] is at or nearest, from 0. */
  fun trackingPosition(tracking: Float): Int = position((tracking - TrackingLowest) / TrackingSpan, TrackingPositions)

  /** Which of the eleven wear positions [wear] is at or nearest, from 0. */
  fun wearPosition(wear: Float): Int = position(wear, WearPositions)

  /** The tracking one position [up] or down from [tracking]. */
  fun stepTracking(
    tracking: Float,
    up: Boolean,
  ): Float {
    val share = step((tracking - TrackingLowest) / TrackingSpan, TrackingPositions, up)
    return TrackingLowest + share * TrackingSpan
  }

  /** The wear one position [up] or down from [wear]. */
  fun stepWear(
    wear: Float,
    up: Boolean,
  ): Float = step(wear, WearPositions, up)

  private fun position(
    share: Float,
    positions: Int,
  ): Int = (share * (positions - 1)).roundToInt().coerceIn(0, positions - 1)

  private fun step(
    share: Float,
    positions: Int,
    up: Boolean,
  ): Float {
    val last = positions - 1
    val at = share * last
    val next = if (up) floor(at + Slack).toInt() + 1 else ceil(at - Slack).toInt() - 1
    return next.coerceIn(0, last).toFloat() / last
  }
}

/**
 * What the remote's keys are set to and what they report. [tracking] runs from -1 to 1 and
 * [wear] from 0 to 1.
 */
@Immutable
data class RemoteControls(
  val tracking: Float,
  val wear: Float,
  val tapeSpeed: TapeSpeed,
  val onTracking: (Float) -> Unit,
  val onWear: (Float) -> Unit,
  val onTapeSpeed: (TapeSpeed) -> Unit,
  val onReset: () -> Unit,
  /** Winds to the start of the video before, or of this one. */
  val onIndexBack: () -> Unit,
  /** Winds to the start of the next video. */
  val onIndexForward: () -> Unit,
  /** The number of the video the deck is at, or winds to, counting from 1. */
  val indexNumber: Int,
  /** Whether the tape has another video to wind to. A tape of one has its index keys dead. */
  val indexLive: Boolean,
  val enabled: Boolean = true,
  /** Whether a camera stamps the date on its picture, for a remote with a key for it. */
  val dateStamp: Boolean = true,
  val onDateStamp: (Boolean) -> Unit = {},
  /** The DISPLAY key is on: the on-screen display stays up and does not hide. */
  val displayAlways: Boolean = false,
  val onDisplay: () -> Unit = {},
  /** The ZOOM key is on: the picture fills the television's tube. */
  val zoom: Boolean = false,
  /** Whether ZOOM has anything to fill the tube with. With nothing, its key is dead. */
  val zoomLive: Boolean = true,
  val onZoom: () -> Unit = {},
  /** Puts the remote away, for a remote that is out over the deck. Null leaves the remote without the mark. */
  val onPutAway: (() -> Unit)? = null,
)

private enum class RemoteControl {
  Tracking,
  Wear,
  Speed,
  Index,
  Stamp,
  Display,
  Zoom,
}

/**
 * The deck's remote: a minus and a plus key for tracking and for wear, which repeat while
 * held, three latching keys for the tape speed, a latching DISPLAY key and a latching ZOOM key, and at its foot the index keys and reset. Its display names the control touched
 * last and its value, and its light flashes on every press, also on one that changes nothing. A
 * remote that can be put away has a mark for that at the end of its top row.
 */
@Composable
fun Remote(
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
      Lcd(touched, controls)
      StepRow(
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
        WearFader(controls.wear, controls.enabled) { wear ->
          press(RemoteControl.Wear)
          controls.onWear(wear)
        }
      } else {
        StepRow(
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
        SpeedKeys(controls, Modifier.weight(SpeedKeysShare)) { speed ->
          press(RemoteControl.Speed)
          controls.onTapeSpeed(speed)
        }
        if (skin.stampKey) {
          StampKey(controls, Modifier.weight(1f)) {
            press(RemoteControl.Stamp)
            controls.onDateStamp(!controls.dateStamp)
          }
        }
        DisplayKey(controls, Modifier.weight(1f)) {
          press(RemoteControl.Display)
          controls.onDisplay()
        }
        ZoomKey(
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

/**
 * The deck's name, the window the signal leaves by, and the light beside it that flashes on a press.
 * With [onPutAway] the mark that puts the remote away is at the end.
 */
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

/**
 * The mark that puts the remote away. It is printed on the body and is not a key, so the
 * top row stays as shallow as it was. A finger has the minimum touch target around it.
 */
@Composable
private fun PutAwayMark(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val skin = LocalHardwareSet.current.remote
  val interactionSource = remember { MutableInteractionSource() }
  val focused by interactionSource.collectIsFocusedAsState()
  Box(
    modifier =
      modifier
        .size(Theme.sizes.iconMedium)
        .then(
          if (focused) Modifier.border(Theme.borders.regular, Theme.colors.focusRing, Theme.shapes.pill) else Modifier,
        ).clickable(
          interactionSource = interactionSource,
          indication = null,
          role = Role.Button,
          onClick = onClick,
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

@Composable
private fun Lcd(
  touched: RemoteControl,
  controls: RemoteControls,
) {
  val skin = LocalHardwareSet.current.remote
  val name =
    when (touched) {
      RemoteControl.Tracking -> Res.string.remote_lcd_tracking
      RemoteControl.Wear -> Res.string.remote_lcd_wear
      RemoteControl.Speed -> Res.string.remote_lcd_speed
      RemoteControl.Index -> Res.string.remote_lcd_index
      RemoteControl.Stamp -> Res.string.remote_lcd_date
      RemoteControl.Display -> Res.string.remote_lcd_display
      RemoteControl.Zoom -> Res.string.remote_lcd_zoom
    }
  val value =
    when (touched) {
      RemoteControl.Tracking -> {
        val offset = RemoteSteps.trackingPosition(controls.tracking) - RemoteSteps.TrackingPositions / 2
        if (offset > 0) "+$offset" else "$offset"
      }
      RemoteControl.Wear -> {
        stringResource(Res.string.remote_wear_value, (controls.wear * Percent).roundToInt())
      }
      RemoteControl.Speed -> {
        stringResource(controls.tapeSpeed.osd)
      }
      RemoteControl.Index -> {
        controls.indexReading?.toString() ?: stringResource(Res.string.remote_lcd_index_none)
      }
      RemoteControl.Stamp -> {
        stringResource(if (controls.dateStamp) Res.string.remote_lcd_on else Res.string.remote_lcd_off)
      }
      RemoteControl.Display -> {
        stringResource(if (controls.displayAlways) Res.string.remote_lcd_on else Res.string.remote_lcd_off)
      }
      RemoteControl.Zoom -> {
        stringResource(
          when {
            !controls.zoomLive -> Res.string.remote_lcd_zoom_none
            controls.zoom -> Res.string.remote_lcd_on
            else -> Res.string.remote_lcd_off
          },
        )
      }
    }
  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .height(Theme.sizes.remoteLcd)
        .background(skin.displayGround, Theme.shapes.xs)
        .padding(horizontal = Theme.spacing.sm)
        .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(name, color = skin.displayGlow, style = Theme.typography.readout, maxLines = 1)
    Text(value, color = skin.displayGlow, style = Theme.typography.readout, maxLines = 1)
  }
}

@Composable
private fun StepRow(
  label: StringResource,
  less: StringResource,
  more: StringResource,
  enabled: Boolean,
  onStep: (up: Boolean) -> Unit,
  meter: @Composable () -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.xxs)) {
    Text(label, color = LocalHardwareSet.current.remote.label, style = Theme.typography.caption, maxLines = 1)
    Row(
      modifier = Modifier.height(Theme.sizes.touchTarget + Theme.elevation.sm),
      horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      StepKey(up = false, description = less, enabled = enabled, onStep = onStep)
      Box(
        modifier = Modifier.weight(1f).padding(bottom = Theme.elevation.sm).clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
      ) {
        meter()
      }
      StepKey(up = true, description = more, enabled = enabled, onStep = onStep)
    }
  }
}

/** A minus or a plus key. Held down, it steps again and again, and the tap that ends the hold does not step once more. */
@Composable
private fun StepKey(
  up: Boolean,
  description: StringResource,
  enabled: Boolean,
  onStep: (up: Boolean) -> Unit,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val hold = remember { HoldTracker() }
  var held by remember { mutableStateOf(false) }
  val step by rememberUpdatedState(onStep)
  HoldEffect(interactionSource, hold) { held = it }
  LaunchedEffect(held, enabled) {
    while (held && enabled) {
      step(up)
      delay(RepeatMillis)
    }
  }

  HardwareKey(
    icon = if (up) Icons.Plus else Icons.Minus,
    contentDescription = stringResource(description),
    onClick = { if (!hold.consumeClick()) onStep(up) },
    modifier = Modifier.width(Theme.sizes.remoteStepKey).height(Theme.sizes.touchTarget + Theme.elevation.sm),
    enabled = enabled,
    skin = LocalHardwareSet.current.remote.stepKeys,
    interactionSource = interactionSource,
  )
}

/** Nine segments, of which the one the tracking is at is lit. The centre one is taller. */
@Composable
private fun TrackingMeter(position: Int) {
  Row(
    modifier = Modifier.fillMaxWidth().height(meterHeight()),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    repeat(RemoteSteps.TrackingPositions) { index ->
      val centre = index == RemoteSteps.TrackingPositions / 2
      Segment(lit = index == position, tall = centre)
    }
  }
}

/** Ten segments, lit up to the wear: none at the lowest of its eleven positions and all at the highest. */
@Composable
private fun WearMeter(position: Int) {
  Row(
    modifier = Modifier.fillMaxWidth().height(meterHeight()),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    repeat(RemoteSteps.WearPositions - 1) { index ->
      Segment(lit = index < position, tall = false)
    }
  }
}

/** A meter's height: its tallest segment's. A remote with bar meters has taller segments. */
@Composable
private fun meterHeight(): Dp {
  val mark = Theme.sizes.remoteMeterMark
  return if (LocalHardwareSet.current.remote.tallMeter) mark * TallMeter else mark
}

@Composable
private fun Segment(
  lit: Boolean,
  tall: Boolean,
) {
  val skin = LocalHardwareSet.current.remote
  val height =
    when {
      skin.tallMeter && tall -> Theme.sizes.remoteMeterMark * TallMeter
      skin.tallMeter -> Theme.sizes.remoteMeterMark
      tall -> Theme.sizes.remoteMeterMark
      else -> Theme.spacing.xs
    }
  Spacer(
    Modifier
      .size(width = Theme.sizes.remoteMeterSegment, height = height)
      .background(
        color = if (lit) skin.meterOn else skin.meterOff,
        shape = if (skin.tallMeter) Theme.shapes.xs else Theme.shapes.pill,
      ).then(
        if (skin.tallMeter) Modifier.border(Theme.borders.thin / 2, skin.outline, Theme.shapes.xs) else Modifier,
      ),
  )
}

@Composable
private fun SpeedKeys(
  controls: RemoteControls,
  modifier: Modifier = Modifier,
  onPick: (TapeSpeed) -> Unit,
) {
  val description = stringResource(Res.string.picture_tape_speed)
  val skin = LocalHardwareSet.current.remote
  Column(modifier, verticalArrangement = Arrangement.spacedBy(Theme.spacing.xxs)) {
    Text(Res.string.picture_tape_speed, color = skin.label, style = Theme.typography.caption, maxLines = 1)
    Row(
      modifier =
        Modifier
          .height(Theme.sizes.touchTarget + Theme.elevation.sm)
          .selectableGroup()
          .semantics { contentDescription = description },
      horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
    ) {
      TapeSpeed.entries.forEach { speed ->
        val chosen = speed == controls.tapeSpeed
        HardwareKey(
          text = stringResource(speed.osd),
          onClick = { onPick(speed) },
          modifier =
            Modifier.weight(1f).height(Theme.sizes.touchTarget + Theme.elevation.sm).semantics {
              selected =
                chosen
            },
          light = if (chosen) KeyLight.On else KeyLight.Off,
          latched = chosen,
          enabled = controls.enabled,
          skin = skin.speedKeys,
          // A key of any other role reports its `selected` as `checked` on Android; a picture
          // control's segment is a tab, and the remote's speed keys are read the same way.
          role = Role.Tab,
        )
      }
    }
  }
}

/**
 * A camera's date stamp key: it latches, lit while the date is stamped on the picture. A
 * screen reader has it as a switch.
 */
@Composable
private fun StampKey(
  controls: RemoteControls,
  modifier: Modifier = Modifier,
  onToggle: () -> Unit,
) {
  val skin = LocalHardwareSet.current.remote
  val description = stringResource(Res.string.remote_date_description)
  val on = controls.dateStamp
  Column(modifier, verticalArrangement = Arrangement.spacedBy(Theme.spacing.xxs)) {
    Text(Res.string.remote_date_label, color = skin.label, style = Theme.typography.caption, maxLines = 1)
    HardwareKey(
      text = stringResource(Res.string.remote_date_key),
      onClick = onToggle,
      modifier =
        Modifier.fillMaxWidth().height(Theme.sizes.touchTarget + Theme.elevation.sm).semantics {
          contentDescription = description
          toggleableState = ToggleableState(on)
        },
      light = if (on) KeyLight.On else KeyLight.Off,
      latched = on,
      enabled = controls.enabled,
      skin = skin.speedKeys,
      role = Role.Switch,
    )
  }
}

/**
 * The DISPLAY key: it latches, lit while the on-screen display is held up instead of hiding after
 * a few seconds. A screen reader has it as a switch.
 */
@Composable
private fun DisplayKey(
  controls: RemoteControls,
  modifier: Modifier = Modifier,
  onToggle: () -> Unit,
) {
  val skin = LocalHardwareSet.current.remote
  val description = stringResource(Res.string.remote_display_description)
  val on = controls.displayAlways
  Column(modifier, verticalArrangement = Arrangement.spacedBy(Theme.spacing.xxs)) {
    Text(Res.string.remote_display_label, color = skin.label, style = Theme.typography.caption, maxLines = 1)
    HardwareKey(
      text = stringResource(Res.string.remote_display_key),
      onClick = onToggle,
      modifier =
        Modifier.fillMaxWidth().height(Theme.sizes.touchTarget + Theme.elevation.sm).semantics {
          contentDescription = description
          toggleableState = ToggleableState(on)
        },
      light = if (on) KeyLight.On else KeyLight.Off,
      latched = on,
      enabled = controls.enabled,
      skin = skin.speedKeys,
      role = Role.Switch,
    )
  }
}

/**
 * The ZOOM key: it latches, lit while the picture fills the television's tube. With nothing to fill
 * the tube with it is dead, drawn as the dead index keys are, and a press only has the display say
 * so. A screen reader has a live key as a switch.
 */
@Composable
private fun ZoomKey(
  controls: RemoteControls,
  modifier: Modifier = Modifier,
  onDead: () -> Unit,
  onToggle: () -> Unit,
) {
  val skin = LocalHardwareSet.current.remote
  val dead = !controls.zoomLive
  val on = controls.zoom && !dead
  val description = stringResource(if (dead) Res.string.action_zoom_dead else Res.string.action_zoom)
  Column(modifier, verticalArrangement = Arrangement.spacedBy(Theme.spacing.xxs)) {
    // The key says the same word, so a screen reader is not read it twice.
    Text(
      text = Res.string.action_zoom,
      color = skin.label,
      style = Theme.typography.caption,
      maxLines = 1,
      modifier = Modifier.clearAndSetSemantics {},
    )
    HardwareKey(
      text = stringResource(Res.string.remote_zoom),
      onClick = onToggle,
      modifier =
        Modifier.fillMaxWidth().height(Theme.sizes.touchTarget + Theme.elevation.sm).semantics {
          contentDescription = description
          if (!dead) toggleableState = ToggleableState(on)
        },
      light = if (on) KeyLight.On else KeyLight.Off,
      latched = on,
      enabled = controls.enabled,
      skin = skin.speedKeys,
      dead = dead,
      onDead = onDead,
      role = if (dead) Role.Button else Role.Switch,
    )
  }
}
