package app.bekindrewind.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import app.bekindrewind.core.domain.look.TapeSpeed
import app.bekindrewind.resources.Res
import app.bekindrewind.resources.picture_tape_speed
import app.bekindrewind.resources.picture_tape_speed_short
import app.bekindrewind.resources.picture_tracking
import app.bekindrewind.resources.picture_wear
import app.bekindrewind.ui.kit.Text
import app.bekindrewind.ui.theme.Motion
import app.bekindrewind.ui.theme.Theme
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private val TrackingRange = -1f..1f

/**
 * What the television's own controls are set to and what they report: the tracking knob,
 * the wear knob and the three-position tape speed switch. [tracking] runs from -1 to 1 and [wear]
 * from 0 to 1.
 */
@Immutable
data class TelevisionControls(
  val tracking: Float,
  val wear: Float,
  val tapeSpeed: TapeSpeed,
  val onTracking: (Float) -> Unit,
  val onWear: (Float) -> Unit,
  val onTapeSpeed: (TapeSpeed) -> Unit,
  val enabled: Boolean = true,
)

/** The strip under the screen of an upright television whose controls work. */
@Composable
internal fun WorkingControlStrip(
  on: Boolean,
  controls: TelevisionControls,
) {
  val control = Theme.sizes.televisionKnobWorking
  Row(
    modifier = Modifier.fillMaxWidth().height(Theme.sizes.televisionStripControls),
    horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
  ) {
    Grille(Modifier.weight(1f).height(control), vertical = false)
    Knobs(controls)
    Labelled(Res.string.picture_tape_speed) {
      SpeedSwitch(controls, upright = false)
    }
    Box(Modifier.height(control), contentAlignment = Alignment.Center) { PowerLight(on) }
  }
}

/** The column beside the screen of a television on its side whose controls work. */
@Composable
internal fun WorkingControlColumn(
  on: Boolean,
  controls: TelevisionControls,
) {
  Column(
    // A television too short for its controls, on a small phone on its side, scrolls them.
    modifier =
      Modifier
        .fillMaxHeight()
        .width(Theme.sizes.televisionStripWideControls)
        .verticalScroll(rememberScrollState()),
    verticalArrangement = Arrangement.SpaceBetween,
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Knobs(controls)
    Labelled(Res.string.picture_tape_speed_short) {
      SpeedSwitch(controls, upright = true)
    }
    PowerLight(on)
  }
}

@Composable
private fun Knobs(controls: TelevisionControls) {
  Labelled(Res.string.picture_tracking) {
    Knob(
      value = controls.tracking,
      onValueChange = controls.onTracking,
      contentDescription = stringResource(Res.string.picture_tracking),
      valueRange = TrackingRange,
      enabled = controls.enabled,
    )
  }
  Labelled(Res.string.picture_wear) {
    Knob(
      value = controls.wear,
      onValueChange = controls.onWear,
      contentDescription = stringResource(Res.string.picture_wear),
      enabled = controls.enabled,
    )
  }
}

@Composable
private fun Labelled(
  label: StringResource,
  control: @Composable () -> Unit,
) {
  Column(
    verticalArrangement = Arrangement.spacedBy(Theme.spacing.xxs),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    control()
    Text(label, color = HardwareColors.televisionDetail, style = Theme.typography.caption, maxLines = 1)
  }
}

/**
 * The tape speed switch: a slot with three positions and a cap that slides to the chosen one. A
 * position is as tall as a touch target when the switch lies flat, where the slot is drawn thinner
 * than what can be touched.
 */
@Composable
private fun SpeedSwitch(
  controls: TelevisionControls,
  upright: Boolean,
) {
  val sizes = Theme.sizes
  val shape = Theme.shapes.xs
  val rim = Theme.borders.regular
  val gap = Theme.borders.thin
  val speeds = TapeSpeed.entries
  val position =
    animateFloatAsState(
      targetValue = speeds.indexOf(controls.tapeSpeed).toFloat(),
      animationSpec = Motion.Clunk,
      label = "SpeedSwitch",
    )
  val description = stringResource(Res.string.picture_tape_speed)
  val slot =
    Modifier
      .selectableGroup()
      .semantics { contentDescription = description }
      .drawBehind {
        val depth = if (upright) size.width else sizes.televisionSwitchDepth.toPx()
        val body =
          if (upright) {
            Rect(Offset.Zero, size)
          } else {
            Rect(
              0f,
              (size.height - depth) / 2f,
              size.width,
              (size.height + depth) / 2f,
            )
          }
        fill(shape, body, HardwareColors.televisionDetailOutline)
        fill(shape, body.deflate(rim.toPx()), HardwareColors.televisionDetail)
        val track = body.deflate(rim.toPx() + gap.toPx())
        val step = (if (upright) track.height else track.width) / speeds.size
        val mirrored = !upright && layoutDirection == LayoutDirection.Rtl
        val place = if (mirrored) speeds.lastIndex - position.value else position.value
        val cap =
          if (upright) {
            Rect(Offset(track.left, track.top + place * step), Size(track.width, step))
          } else {
            Rect(Offset(track.left + place * step, track.top), Size(step, track.height))
          }
        fill(shape, cap, HardwareColors.televisionBody)
      }

  val positions: @Composable (Modifier) -> Unit = { each ->
    speeds.forEach { speed ->
      val chosen = speed == controls.tapeSpeed
      Box(
        modifier =
          each.selectable(
            selected = chosen,
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            enabled = controls.enabled,
            role = Role.Tab,
            onClick = { controls.onTapeSpeed(speed) },
          ),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = stringResource(speed.osd),
          color = if (chosen) HardwareColors.televisionDetail else HardwareColors.televisionBody,
          style = Theme.typography.caption,
          maxLines = 1,
        )
      }
    }
  }

  if (upright) {
    Column(slot.size(sizes.televisionKnobWorking, sizes.televisionSwitchUpright)) {
      positions(Modifier.weight(1f).fillMaxWidth())
    }
  } else {
    Row(slot.size(sizes.televisionSwitch, sizes.televisionKnobWorking)) {
      positions(Modifier.weight(1f).fillMaxHeight())
    }
  }
}

private fun DrawScope.fill(
  shape: Shape,
  bounds: Rect,
  color: Color,
) {
  translate(bounds.left, bounds.top) {
    drawOutline(shape.createOutline(bounds.size, layoutDirection, this), color)
  }
}
