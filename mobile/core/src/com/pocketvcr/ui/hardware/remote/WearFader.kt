package com.pocketvcr.ui.hardware.remote

import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.picture_wear
import com.pocketvcr.resources.remote_wear_value
import com.pocketvcr.ui.hardware.HardwareColors
import com.pocketvcr.ui.hardware.LocalHardwareSet
import com.pocketvcr.ui.hardware.RemoteSkin
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

private const val Percent = 100
private const val CapHeight = 0.8f
private const val BarHeight = 0.38f
private val CapWidth = 24.dp
private val BarWidth = 4.dp

internal object WearFaderSteps {
  private const val Last = RemoteSteps.WearPositions - 1

  fun wear(position: Int): Float = position.coerceIn(0, Last).toFloat() / Last

  /**
   * Gives the position nearest [x]. The cap's middle stays half of [cap] from either end. [mirrored] is a layout that
   * runs right to left.
   */
  fun positionAt(
    x: Float,
    width: Float,
    cap: Float,
    mirrored: Boolean = false,
  ): Int {
    val run = width - cap
    if (run <= 0f) return 0
    val along = ((x - cap / 2f) / run).coerceIn(0f, 1f)
    return ((if (mirrored) 1f - along else along) * Last).roundToInt()
  }
}

/**
 * Sets wear on the wear keys' positions. [onMove] is told of every tap and of a drag that changes the position, so
 * the remote's light flashes as it does for a key.
 */
@Composable
internal fun WearFader(
  wear: Float,
  enabled: Boolean,
  onMove: (wear: Float) -> Unit,
  modifier: Modifier = Modifier,
) {
  val skin = LocalHardwareSet.current.remote
  val position = RemoteSteps.wearPosition(wear)
  val at by rememberUpdatedState(position)
  val move by rememberUpdatedState(onMove)
  val mirrored = LocalLayoutDirection.current == LayoutDirection.Rtl
  val label = stringResource(Res.string.picture_wear)
  val value = stringResource(Res.string.remote_wear_value, (WearFaderSteps.wear(position) * Percent).roundToInt())
  val lip = Theme.elevation.sm
  val line = Theme.borders.thin

  Column(modifier, verticalArrangement = Arrangement.spacedBy(Theme.spacing.xxs)) {
    Text(label, color = skin.label, style = Theme.typography.caption, maxLines = 1)
    Spacer(
      Modifier
        .fillMaxWidth()
        .height(Theme.sizes.touchTarget + lip)
        .semantics {
          contentDescription = label
          stateDescription = value
          progressBarRangeInfo =
            ProgressBarRangeInfo(WearFaderSteps.wear(position), 0f..1f, RemoteSteps.WearPositions - 2)
          if (enabled) {
            setProgress { target ->
              move(WearFaderSteps.wear((target * (RemoteSteps.WearPositions - 1)).roundToInt()))
              true
            }
          } else {
            disabled()
          }
        }.focusable(enabled)
        .onKeyEvent { event ->
          val step =
            when (event.key.takeIf { enabled && event.type == KeyEventType.KeyDown }) {
              Key.DirectionRight -> if (mirrored) -1 else 1
              Key.DirectionLeft -> if (mirrored) 1 else -1
              else -> 0
            }
          if (step != 0) move(WearFaderSteps.wear(at + step))
          step != 0
        }.pointerInput(enabled, mirrored) {
          if (!enabled) return@pointerInput
          detectTapGestures { tap ->
            move(WearFaderSteps.wear(WearFaderSteps.positionAt(tap.x, size.width.toFloat(), CapWidth.toPx(), mirrored)))
          }
        }.pointerInput(enabled, mirrored) {
          if (!enabled) return@pointerInput
          detectHorizontalDragGestures { change, _ ->
            change.consume()
            val to = WearFaderSteps.positionAt(change.position.x, size.width.toFloat(), CapWidth.toPx(), mirrored)
            if (to != at) move(WearFaderSteps.wear(to))
          }
        }.drawBehind {
          drawFader(
            position = if (mirrored) RemoteSteps.WearPositions - 1 - position else position,
            mirrored = mirrored,
            skin = skin,
            enabled = enabled,
            lip = lip.toPx(),
            line = line.toPx(),
          )
        },
    )
  }
}

// [position] counts from the left, whichever way the layout runs.
private fun DrawScope.drawFader(
  position: Int,
  mirrored: Boolean,
  skin: RemoteSkin,
  enabled: Boolean,
  lip: Float,
  line: Float,
) {
  val last = RemoteSteps.WearPositions - 1
  val cap = Size(CapWidth.toPx(), (size.height - lip) * CapHeight)
  val run = size.width - cap.width
  val middle = (size.height - lip) / 2f
  val bar = Size(BarWidth.toPx(), (size.height - lip) * BarHeight)

  fun x(at: Int): Float = cap.width / 2f + run * at / last

  drawLine(HardwareColors.slot, Offset(x(0), middle), Offset(x(last), middle), strokeWidth = line * 2)
  for (at in 0..last) {
    val passed = if (mirrored) at >= position && at < last else at in 1..position
    drawRoundRect(
      color = if (passed) skin.meterOn else skin.meterOff,
      topLeft = Offset(x(at) - bar.width / 2f, middle - bar.height / 2f),
      size = bar,
      cornerRadius = CornerRadius(line / 2f),
    )
  }

  val keys = skin.keys
  val capAt = Offset(x(position) - cap.width / 2f, middle - cap.height / 2f)
  val corner = CornerRadius(line)
  drawRoundRect(keys.lip, capAt + Offset(0f, lip), cap, corner)
  drawRoundRect(if (enabled) keys.cap else keys.capPressed, capAt, cap, corner)
  drawRoundRect(keys.outline, capAt, cap, corner, style = Stroke(line))
  drawLine(
    color = if (enabled) keys.ink else keys.inkOff,
    start = Offset(x(position), capAt.y + line * 2),
    end = Offset(x(position), capAt.y + cap.height - line * 2),
    strokeWidth = line,
  )
}
