package com.pocketvcr.ui.hardware.cassette

import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.draw.DrawResult
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.VectorPainter
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import com.pocketvcr.designsystem.theme.SleeveColor
import com.pocketvcr.ui.drawing.turnedShadowOffset
import com.pocketvcr.ui.hardware.HardwareColors
import kotlin.math.roundToInt

private fun CacheDrawScope.measureName(
  measurer: TextMeasurer,
  text: String,
  style: TextStyle,
  unit: Float,
  maxWidthPx: Float,
): TextLayoutResult {
  val constraints = Constraints(maxWidth = maxWidthPx.roundToInt().coerceAtLeast(0))
  val layouts =
    CassetteTopUnits.NameSizes.asSequence().map { size ->
      measurer.measure(
        text = text,
        style =
          style.copy(
            color = HardwareColors.marker,
            fontSize = (size * unit).toSp(),
            lineHeight = (size * CassetteTopUnits.NameLineRatio * unit).toSp(),
          ),
        overflow = TextOverflow.Ellipsis,
        maxLines = CassetteTopUnits.NameLines,
        constraints = constraints,
      )
    }
  // Two lines at the largest size reach the stripe, so that size is for a name that fits on one.
  return layouts
    .withIndex()
    .firstOrNull { (index, layout) ->
      !layout.hasVisualOverflow && (index > 0 || layout.lineCount == 1)
    }?.value ?: layouts.last()
}

internal fun CacheDrawScope.drawTopView(
  measurer: TextMeasurer,
  label: String,
  print: Pair<String, String>,
  nameStyle: TextStyle,
  printStyle: TextStyle,
  sleeveColor: SleeveColor,
  outline: Color,
  shadowOffset: Float,
  shadowColor: Color,
  lift: () -> Float,
  turned: () -> Float,
  tape: TapeInView,
  nameReveal: () -> Float,
  renameGlyph: VectorPainter?,
  stripes: () -> List<LabelStripe>? = NoStripes,
): DrawResult {
  val unit = size.width / CassetteTopUnits.Width
  val art = CassetteTopArt()
  val printWidth = (CassetteTopUnits.Label.width - 2 * CassetteTopUnits.PrintInset) * unit
  val prints =
    listOf(print.first, print.second).map {
      measureLine(measurer, it, printStyle, HardwareColors.labelPrint, CassetteTopUnits.PrintSize * unit, printWidth)
    }
  val glyphRoom = if (renameGlyph == null) 0f else CassetteTopUnits.GlyphSize + CassetteTopUnits.GlyphGap
  val name = measureName(measurer, label, nameStyle, unit, (CassetteTopUnits.NameWidth - glyphRoom) * unit)
  val nameAt =
    Offset(
      (CassetteTopUnits.Label.left + CassetteTopUnits.NameLeft) * unit,
      (CassetteTopUnits.Label.top + CassetteTopUnits.NameTop) * unit,
    )
  val lineWidths = List(name.lineCount) { name.getLineRight(it) - name.getLineLeft(it) }
  val glyphSize = Size(CassetteTopUnits.GlyphSize * unit, CassetteTopUnits.GlyphSize * unit)
  val glyphTint = ColorFilter.tint(HardwareColors.marker)

  return onDrawBehind {
    val raised = shadowOffset * lift().coerceIn(0f, 1f)
    if (raised > 0f) {
      val cast = turnedShadowOffset(raised, turned())
      translate(cast.x, cast.y) {
        scale(unit, unit, pivot = Offset.Zero) { drawPath(art.shadow, shadowColor) }
      }
    }
    val position = tape.played().coerceIn(0f, 1f)
    tape.advance(position)
    scale(unit, unit, pivot = Offset.Zero) {
      drawPath(art.body, HardwareColors.shell)
      drawShellDetails()
      drawCassetteDoor(art)
      drawFaceLabel(art, sleeveColor, stripes())
      drawReelWindows(art, tape, position)
      drawPath(art.body, outline, style = Stroke(CassetteTopUnits.Outline))
    }
    drawName(name, nameAt, lineWidths, nameReveal().coerceIn(0f, 1f))
    val printTop =
      CassetteTopUnits.Label.top * unit + (CassetteTopUnits.PrintRow * unit - prints.first().size.height) / 2f
    drawText(
      prints.first(),
      topLeft = Offset((CassetteTopUnits.Label.left + CassetteTopUnits.PrintInset) * unit, printTop),
    )
    drawText(
      prints.last(),
      topLeft =
        Offset(
          (CassetteTopUnits.Label.right - CassetteTopUnits.PrintInset) * unit - prints.last().size.width,
          printTop,
        ),
    )
    renameGlyph?.let { glyph ->
      translate(
        left = (CassetteTopUnits.Label.right - CassetteTopUnits.PrintInset) * unit - glyphSize.width,
        top = (CassetteTopUnits.Label.top + CassetteTopUnits.GlyphCenterY) * unit - glyphSize.height / 2f,
      ) {
        with(glyph) { draw(glyphSize, colorFilter = glyphTint) }
      }
    }
  }
}

private fun DrawScope.drawName(
  name: TextLayoutResult,
  at: Offset,
  lineWidths: List<Float>,
  reveal: Float,
) {
  if (reveal >= 1f) {
    drawText(name, topLeft = at)
    return
  }
  lineReveal(lineWidths, reveal).forEachIndexed { line, written ->
    if (written > 0f) {
      val left = at.x + name.getLineLeft(line)
      clipRect(
        left = left,
        top = at.y + name.getLineTop(line),
        right = left + written,
        bottom = at.y + name.getLineBottom(line),
      ) {
        drawText(name, topLeft = at)
      }
    }
  }
}

private fun DrawScope.drawShellDetails() {
  drawLine(
    color = HardwareColors.shellRaised,
    start = Offset(CassetteTopUnits.BevelInset, CassetteTopUnits.BevelY),
    end = Offset(CassetteTopUnits.Width - CassetteTopUnits.BevelInset, CassetteTopUnits.BevelY),
    strokeWidth = CassetteTopUnits.BevelWidth,
    cap = StrokeCap.Round,
  )
  CassetteTopUnits.Ribs.forEach { y ->
    drawLine(
      color = HardwareColors.shellDetail,
      start = Offset(CassetteTopUnits.RibLeft, y),
      end = Offset(CassetteTopUnits.RibRight, y),
      strokeWidth = CassetteTopUnits.RibWidth,
      cap = StrokeCap.Round,
    )
  }
}

private fun DrawScope.drawCassetteDoor(art: CassetteTopArt) {
  val door = CassetteTopUnits.Door
  drawPath(art.door, HardwareColors.shellRaised)
  drawLine(
    color = HardwareColors.seam,
    start = door.topLeft,
    end = door.topRight,
    strokeWidth = CassetteTopUnits.DoorSeamWidth,
  )
  drawLine(
    color = HardwareColors.shellDetail,
    start = Offset(door.left + CassetteTopUnits.DoorLineInset, CassetteTopUnits.DoorLineY),
    end = Offset(door.right - CassetteTopUnits.DoorLineInset, CassetteTopUnits.DoorLineY),
    strokeWidth = CassetteTopUnits.DoorLineWidth,
    cap = StrokeCap.Round,
  )
  drawPath(art.arrow, HardwareColors.shellEmboss)
}

private fun DrawScope.drawFaceLabel(
  art: CassetteTopArt,
  sleeveColor: SleeveColor,
  stripes: List<LabelStripe>?,
) {
  val label = CassetteTopUnits.Label
  clipPath(art.label) {
    drawRect(HardwareColors.label, label.topLeft, label.size)
    drawRect(
      color = sleeveColor.fill,
      topLeft = label.topLeft + Offset(0f, CassetteTopUnits.PrintRow),
      size = label.size.copy(height = CassetteTopUnits.SleeveLine),
    )
    drawLine(
      color = HardwareColors.marker,
      start = Offset(label.left + CassetteTopUnits.RuleInset, label.top + CassetteTopUnits.RuleY),
      end = Offset(label.right - CassetteTopUnits.RuleInset, label.top + CassetteTopUnits.RuleY),
      strokeWidth = CassetteTopUnits.RuleWidth,
      alpha = CassetteTopUnits.RuleAlpha,
    )
    drawRect(
      color = sleeveColor.stripeAccent,
      topLeft = label.topLeft + Offset(0f, CassetteTopUnits.AccentTop),
      size = label.size.copy(height = CassetteTopUnits.AccentHeight),
    )
    val stripeAt = label.topLeft + Offset(0f, CassetteTopUnits.StripeTop)
    val stripe = label.size.copy(height = label.height - CassetteTopUnits.StripeTop)
    if (stripes == null) {
      drawRect(sleeveColor.fill, stripeAt, stripe)
    } else {
      drawLabelStripes(stripes, stripeAt, stripe, CassetteTopUnits.StripeGap)
    }
  }
}

private fun DrawScope.drawReelWindows(
  art: CassetteTopArt,
  tape: TapeInView,
  position: Float,
) {
  val wound = tape.reels.wound().coerceIn(0f, 1f)
  val blur = if (tape.still) 0f else tape.motion.blur
  drawReelWindow(
    window = art.supplyWindow,
    ring = art.supplyRing,
    center = CassetteTopUnits.SupplyCenter,
    packRadius = TapeReels.packRadiusMm((1f - position) * wound) * CassetteTopUnits.UnitsPerMm,
    turns = if (tape.still) 0f else tape.motion.supplyTurns + tape.reels.supplyTurns(),
    blur = blur,
    ticks = CassetteTopUnits.SupplyTicks,
    glare = CassetteTopUnits.SupplyGlare,
  )
  drawReelWindow(
    window = art.takeUpWindow,
    ring = art.takeUpRing,
    center = CassetteTopUnits.TakeUpCenter,
    packRadius = TapeReels.packRadiusMm(position * wound) * CassetteTopUnits.UnitsPerMm,
    turns = if (tape.still) 0f else tape.motion.takeUpTurns + tape.reels.takeUpTurns(),
    blur = blur,
    ticks = CassetteTopUnits.TakeUpTicks,
    glare = CassetteTopUnits.TakeUpGlare,
  )
}

private fun DrawScope.drawReelWindow(
  window: Path,
  ring: Path,
  center: Offset,
  packRadius: Float,
  turns: Float,
  blur: Float,
  ticks: List<Float>,
  glare: Offset,
) {
  drawPath(window, HardwareColors.slot)
  clipPath(window) {
    drawReel(
      center = center,
      packRadius = packRadius,
      hubRadius = CassetteTopUnits.HubRadius,
      turns = turns,
      blur = blur,
      edgeWidth = CassetteTopUnits.PackEdgeWidth,
    )
    ticks.forEach { left ->
      drawRect(
        color = HardwareColors.hub,
        topLeft = Offset(left, center.y - CassetteTopUnits.TickHeight / 2),
        size = Size(CassetteTopUnits.TickWidth, CassetteTopUnits.TickHeight),
      )
    }
    drawLine(
      color = HardwareColors.glare,
      start = glare - CassetteTopUnits.GlareReach,
      end = glare + CassetteTopUnits.GlareReach,
      strokeWidth = CassetteTopUnits.GlareWidth,
    )
  }
  drawPath(ring, HardwareColors.shellRaised, style = Stroke(CassetteTopUnits.WindowRing))
}
