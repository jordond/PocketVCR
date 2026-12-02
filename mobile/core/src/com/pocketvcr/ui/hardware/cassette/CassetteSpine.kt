package com.pocketvcr.ui.hardware.cassette

import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.draw.DrawResult
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import com.pocketvcr.designsystem.theme.SleeveColor
import com.pocketvcr.ui.hardware.HardwareColors

// Shares the top view's grid: 374 by 50.
private object SpineUnits {
  const val Width = 374f
  const val Height = 50f
  const val Corner = 5f
  const val Outline = 3f

  val Label = Rect(26f, 8f, 336f, 42f)
  const val LabelCorner = 2f
  const val StripeWidth = 16f
  const val StripeGap = 1f
  const val AccentWidth = 6f
  const val NameLeft = 58f
  const val NameRight = 328f
  const val NameSize = 23f

  val Ribs = listOf(10f, 16f)
  const val RibTop = 14f
  const val RibBottom = 36f
  const val RibWidth = 2f

  val RecordTab = Rect(346f, 15f, 362f, 35f)
  const val RecordTabCorner = 2f
}

internal fun CacheDrawScope.drawSpineView(
  measurer: TextMeasurer,
  label: String,
  nameStyle: TextStyle,
  sleeveColor: SleeveColor,
  shadowOffset: Float,
  shadowColor: Color,
  stripes: () -> List<LabelStripe>? = NoStripes,
): DrawResult {
  val unit = size.width / SpineUnits.Width
  val inset = SpineUnits.Outline / 2
  val body =
    Path().apply {
      addRoundRect(
        RoundRect(
          Rect(inset, inset, SpineUnits.Width - inset, SpineUnits.Height - inset),
          CornerRadius(SpineUnits.Corner),
        ),
      )
    }
  val labelPath =
    Path().apply {
      addRoundRect(RoundRect(SpineUnits.Label, CornerRadius(SpineUnits.LabelCorner)))
    }
  val name =
    measureLine(
      measurer = measurer,
      text = label,
      style = nameStyle,
      color = HardwareColors.marker,
      sizePx = SpineUnits.NameSize * unit,
      maxWidthPx = (SpineUnits.NameRight - SpineUnits.NameLeft) * unit,
    )

  return onDrawBehind {
    if (shadowOffset > 0f) {
      translate(shadowOffset, shadowOffset) {
        scale(unit, unit, pivot = Offset.Zero) { drawPath(body, shadowColor) }
      }
    }
    scale(unit, unit, pivot = Offset.Zero) {
      drawPath(body, HardwareColors.shell)
      SpineUnits.Ribs.forEach { x ->
        drawLine(
          color = HardwareColors.shellDetail,
          start = Offset(x, SpineUnits.RibTop),
          end = Offset(x, SpineUnits.RibBottom),
          strokeWidth = SpineUnits.RibWidth,
          cap = StrokeCap.Round,
        )
      }
      val label = SpineUnits.Label
      clipPath(labelPath) {
        drawRect(HardwareColors.label, label.topLeft, label.size)
        val band = label.size.copy(width = SpineUnits.StripeWidth)
        val pieces = stripes()
        if (pieces == null) {
          drawRect(sleeveColor.fill, label.topLeft, band)
        } else {
          drawLabelStripes(pieces, label.topLeft, band, SpineUnits.StripeGap, down = true)
        }
        drawRect(
          color = sleeveColor.stripeAccent,
          topLeft = label.topLeft + Offset(SpineUnits.StripeWidth, 0f),
          size = label.size.copy(width = SpineUnits.AccentWidth),
        )
      }
      drawRoundRect(
        color = HardwareColors.slot,
        topLeft = SpineUnits.RecordTab.topLeft,
        size = SpineUnits.RecordTab.size,
        cornerRadius = CornerRadius(SpineUnits.RecordTabCorner),
      )
      drawPath(body, HardwareColors.shellOutline, style = Stroke(SpineUnits.Outline))
    }
    drawText(
      name,
      topLeft =
        Offset(
          SpineUnits.NameLeft * unit,
          SpineUnits.Label.center.y * unit - name.size.height / 2f,
        ),
    )
  }
}
