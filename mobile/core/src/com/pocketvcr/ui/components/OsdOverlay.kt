package com.pocketvcr.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.TextUnit
import com.pocketvcr.ui.ktx.rememberLoopPhase
import com.pocketvcr.ui.theme.Motion
import com.pocketvcr.ui.theme.Theme

private const val TextHeightShare = 0.08f
private const val InsetShare = 0.05f
private const val CentreHeightShare = 0.16f
private const val ShadowShare = 2f / 22f

// The battery gauge, in shares of the text's size: the board's is 30 by 14 beside text of 20.
private const val BatteryWidth = 1.5f
private const val BatteryHeight = 0.7f
private const val BatteryLine = 0.1f
private const val BatteryCells = 3
private const val BatteryNubWidth = 0.15f
private const val BatteryNubHeight = 0.35f
private const val BatteryGap = 0.4f
private const val BatteryBlinkOn = 0.5f
private const val BatteryDim = 0.25f

/**
 * The VCR's on-screen display: up to three pieces of text in the corners of the picture, a second
 * line under the top left one ([belowTopLeft]) and one large word in the middle, in white with a hard black offset. It fills the picture it is placed over and sizes its text from the
 * picture's height, because the text belongs to the picture and not to the interface. The corners
 * are physical, not start and end: a VCR draws them the same way in every language.
 *
 * A camera's screen adds two things of its own: a [battery] gauge before the top right text, two
 * cells of three with the second blinking, and a date [stamp] in amber over the bottom left text.
 */
@Composable
fun OsdOverlay(
  modifier: Modifier = Modifier,
  topLeft: String? = null,
  belowTopLeft: String? = null,
  topRight: String? = null,
  bottomLeft: String? = null,
  centre: String? = null,
  battery: Boolean = false,
  stamp: String? = null,
) {
  val measurer = rememberTextMeasurer()
  val style = Theme.typography.osd
  val description = listOfNotNull(topLeft, belowTopLeft, topRight, stamp, bottomLeft, centre).joinToString()
  val blink = if (battery) rememberLoopPhase(Motion.BlinkLoop, label = "OsdBattery") else null
  // The display is drawn again when the battery goes on or off, and not for each frame between.
  val batteryLit = remember(blink) { blink?.let { derivedStateOf { it.value < BatteryBlinkOn } } }

  Spacer(
    modifier
      .semantics { contentDescription = description }
      .drawWithCache {
        val textSize = size.height * TextHeightShare
        val inset = size.height * InsetShare
        val shadow = Offset(textSize * ShadowShare, textSize * ShadowShare)
        val sized = style.copy(fontSize = textSize.toSp(), lineHeight = TextUnit.Unspecified)

        fun measure(text: String?): TextLayoutResult? =
          text?.takeIf { size.height > 0f }?.let { measurer.measure(it, sized, maxLines = 1) }

        val top = measure(topLeft)
        val second = measure(belowTopLeft)
        val end = measure(topRight)
        val bottom = measure(bottomLeft)
        val stamped = measure(stamp)
        val big =
          centre?.takeIf { size.height > 0f }?.let {
            measurer.measure(it, sized.copy(fontSize = (size.height * CentreHeightShare).toSp()), maxLines = 1)
          }

        onDrawBehind {
          big?.let {
            val at = Offset((size.width - it.size.width) / 2, (size.height - it.size.height) / 2)
            drawOsdLine(it, at, Offset(it.size.height * ShadowShare, it.size.height * ShadowShare))
          }
          top?.let { drawOsdLine(it, Offset(inset, inset), shadow) }
          second?.let { drawOsdLine(it, Offset(inset, inset + it.size.height), shadow) }
          end?.let {
            drawOsdLine(it, Offset(size.width - inset - it.size.width, inset), shadow)
          }
          if (batteryLit != null && size.height > 0f) {
            val line = end?.size?.height?.toFloat() ?: textSize
            val right = size.width - inset - (end?.let { it.size.width + textSize * BatteryGap } ?: 0f)
            val dim = if (batteryLit.value) 1f else BatteryDim
            drawBattery(textSize, Offset(right, inset + line / 2), shadow, dim)
          }
          bottom?.let {
            drawOsdLine(it, Offset(inset, size.height - inset - it.size.height), shadow)
          }
          stamped?.let {
            val under = bottom?.size?.height ?: 0
            val at = Offset(inset, size.height - inset - under - it.size.height)
            drawOsdLine(it, at, shadow, HardwareColors.osdStamp)
          }
        }
      },
  )
}

private fun DrawScope.drawOsdLine(
  line: TextLayoutResult,
  at: Offset,
  shadow: Offset,
  color: Color = HardwareColors.osd,
) {
  drawText(line, color = HardwareColors.osdShadow, topLeft = at + shadow)
  drawText(line, color = color, topLeft = at)
}

/**
 * A battery of three cells, the first full, the second at [blink] and the third empty. [end] is
 * the middle of its right edge, and [unit] the size of the text it is beside.
 */
private fun DrawScope.drawBattery(
  unit: Float,
  end: Offset,
  shadow: Offset,
  blink: Float,
) {
  val line = unit * BatteryLine
  val nub = Size(unit * BatteryNubWidth, unit * BatteryNubHeight)
  val case = Size(unit * BatteryWidth, unit * BatteryHeight)
  val caseAt = Offset(end.x - nub.width - line - case.width, end.y - case.height / 2)
  val nubAt = Offset(end.x - nub.width, end.y - nub.height / 2)
  // The outline is drawn inside the case's edge, and the cells a line's width inside the outline.
  val stroke = Stroke(line)
  val inner = Offset(line / 2, line / 2)
  val outline = Size(case.width - line, case.height - line)
  val cell = Size((case.width - line * (BatteryCells + 3)) / BatteryCells, case.height - line * 4)

  drawRect(HardwareColors.osdShadow, caseAt + inner + shadow, outline, style = stroke)
  drawRect(HardwareColors.osdShadow, nubAt + shadow, nub)
  drawRect(HardwareColors.osd, caseAt + inner, outline, style = stroke)
  drawRect(HardwareColors.osd, nubAt, nub)
  val first = caseAt + Offset(line * 2, line * 2)
  drawRect(HardwareColors.osd, first, cell)
  drawRect(HardwareColors.osd, first + Offset(cell.width + line, 0f), cell, alpha = blink)
}

/** What the television shows when the deck has no picture to give it: stop, empty and loading. */
@Composable
fun BlueScreen(modifier: Modifier = Modifier) {
  Box(modifier.background(HardwareColors.blueScreen))
}

private class PreviewOsd(
  val topLeft: String? = null,
  val belowTopLeft: String? = null,
  val topRight: String? = null,
  val bottomLeft: String? = null,
  val centre: String? = null,
  val battery: Boolean = false,
  val stamp: String? = null,
)

private class OsdProvider : PreviewParameterProvider<PreviewOsd> {
  override val values =
    sequenceOf(
      PreviewOsd(topLeft = "PLAY", topRight = "SP", bottomLeft = "0:12:34"),
      PreviewOsd(topLeft = "TRACKING", belowTopLeft = "----|+---"),
      PreviewOsd(topLeft = "STOP", topRight = "SP", bottomLeft = "0:12:34", centre = "REW"),
      PreviewOsd(topLeft = "PLAY", topRight = "SP", bottomLeft = "0:12:34", battery = true, stamp = "AUG 14 1994"),
      PreviewOsd(topRight = "EP"),
      PreviewOsd(topLeft = "NO SIGNAL"),
      PreviewOsd(),
    )
}

@Preview(widthDp = 320)
@Composable
private fun OsdOverlayPreview(
  @PreviewParameter(OsdProvider::class) osd: PreviewOsd,
) {
  Theme {
    Box(Modifier.background(Theme.colors.ground).padding(Theme.spacing.md)) {
      Box(Modifier.fillMaxWidth().aspectRatio(4f / 3f)) {
        BlueScreen(Modifier.matchParentSize())
        OsdOverlay(
          modifier = Modifier.matchParentSize(),
          topLeft = osd.topLeft,
          belowTopLeft = osd.belowTopLeft,
          topRight = osd.topRight,
          bottomLeft = osd.bottomLeft,
          centre = osd.centre,
          battery = osd.battery,
          stamp = osd.stamp,
        )
      }
    }
  }
}
