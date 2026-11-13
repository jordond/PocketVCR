package app.bekindrewind.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import app.bekindrewind.ui.theme.ShadowCast
import app.bekindrewind.ui.theme.Theme
import app.bekindrewind.ui.theme.offsetShadow

private const val SweepDegrees = 270f
private const val PointerReach = 0.42f
private const val KeySteps = 20

/**
 * A knob on the television that works. Its pointer sweeps three quarters of a turn across
 * [valueRange], and stands straight up at the middle of it.
 *
 * It is turned by dragging along either axis, right or up for more, and not by a rotary gesture,
 * which a thumb cannot make on a knob this small. While it is held it follows the finger and not
 * [value], so an owner that snaps the value, as tracking does at its centre, cannot trap the knob
 * there: the pointer settles on [value] when it is let go. To a screen reader it is a slider, and
 * the arrow keys turn it.
 */
@Composable
fun Knob(
  value: Float,
  onValueChange: (Float) -> Unit,
  contentDescription: String,
  modifier: Modifier = Modifier,
  valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
  enabled: Boolean = true,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val focused by interactionSource.collectIsFocusedAsState()
  val current by rememberUpdatedState(value)
  val report by rememberUpdatedState(onValueChange)
  var held by remember { mutableStateOf<Float?>(null) }

  val span = valueRange.endInclusive - valueRange.start
  val travel = Theme.sizes.televisionKnobTravel
  val shape = Theme.shapes.circle
  val rim = Theme.borders.regular
  val pointer = Theme.borders.bold

  fun turnTo(target: Float) {
    report(target.coerceIn(valueRange))
  }

  Spacer(
    modifier
      .size(Theme.sizes.televisionKnobWorking)
      .semantics {
        this.contentDescription = contentDescription
        progressBarRangeInfo = ProgressBarRangeInfo(value, valueRange)
        if (enabled) {
          setProgress { target ->
            turnTo(target)
            true
          }
        } else {
          disabled()
        }
      }.onKeyEvent { event ->
        val step =
          when (event.key) {
            Key.DirectionRight, Key.DirectionUp -> span / KeySteps
            Key.DirectionLeft, Key.DirectionDown -> -span / KeySteps
            else -> null
          }
        if (!enabled || step == null) return@onKeyEvent false
        if (event.type == KeyEventType.KeyDown) turnTo(current + step)
        true
      }.focusable(enabled, interactionSource)
      .pointerInput(enabled, span, travel) {
        if (!enabled) return@pointerInput
        detectDragGestures(
          onDragStart = { held = current },
          onDragEnd = { held = null },
          onDragCancel = { held = null },
        ) { change, drag ->
          change.consume()
          val target = ((held ?: current) + (drag.x - drag.y) / travel.toPx() * span).coerceIn(valueRange)
          held = target
          report(target)
        }
      }.offsetShadow(rim, shape, HardwareColors.televisionDetailOutline, ShadowCast.Below)
      .background(HardwareColors.televisionDetail, shape)
      .border(rim, if (focused) Theme.colors.focusRing else HardwareColors.televisionDetailOutline, shape)
      .drawBehind {
        val shown = held ?: value
        val turn = if (span > 0f) ((shown - valueRange.start) / span - 0.5f) * SweepDegrees else 0f
        rotate(turn) {
          drawLine(
            color = HardwareColors.televisionBody,
            start = Offset(center.x, rim.toPx() + pointer.toPx()),
            end = Offset(center.x, size.height * PointerReach),
            strokeWidth = pointer.toPx(),
            cap = StrokeCap.Round,
          )
        }
      },
  )
}
