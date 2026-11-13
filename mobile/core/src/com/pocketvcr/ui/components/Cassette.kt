package com.pocketvcr.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.draw.DrawResult
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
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
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.cassette_description
import com.pocketvcr.resources.cassette_tape_length
import com.pocketvcr.resources.export_rename
import com.pocketvcr.ui.icons.Icons
import com.pocketvcr.ui.theme.SleeveColor
import com.pocketvcr.ui.theme.Theme
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt
import kotlin.time.Duration

enum class CassetteView(
  internal val aspectRatio: Float,
) {
  Top(187f / 103f),
  Spine(187f / 25f),
}

/**
 * A VHS cassette, drawn in vectors so it scales and animates. [CassetteView.Top] is the cassette
 * seen from above with the door edge at the bottom, which is the edge that enters the deck.
 * [CassetteView.Spine] is the rear edge, which is what shows in the deck's slot.
 *
 * [played] is the fraction of the tape that has passed and is read while drawing, so a moving
 * position redraws the reels without recomposing. The reels turn as [played] moves, at the speed a
 * tape of [runtime] would turn them. Set [winding] while the deck winds at full speed: the hub
 * teeth are then drawn as a blur, because they would otherwise strobe. [nameReveal] is how much of
 * the name has been written on the face label, from 0 to 1, and is read while drawing.
 *
 * With [onLabelClick] the face label of the top view is a button that renames the tape, and shows
 * the rename glyph at its right.
 */
@Composable
fun Cassette(
  label: String,
  sleeveColor: SleeveColor,
  modifier: Modifier = Modifier,
  view: CassetteView = CassetteView.Top,
  played: () -> Float = { 0f },
  runtime: Duration = TapeReels.StandardRuntime,
  winding: Boolean = false,
  elevation: Dp = Theme.elevation.none,
  shadowColor: Color = Theme.colors.primary,
  nameReveal: () -> Float = { 1f },
  onLabelClick: (() -> Unit)? = null,
) {
  val description = stringResource(Res.string.cassette_description, label)
  val tapeLength = stringResource(Res.string.cassette_tape_length)
  val measurer = rememberTextMeasurer()
  val nameStyle = Theme.typography.hand
  val printStyle = Theme.typography.caption
  val renames = onLabelClick != null && view == CassetteView.Top
  val renameGlyph = if (renames) rememberVectorPainter(Icons.Rename) else null

  Box(
    modifier
      .aspectRatio(view.aspectRatio)
      .semantics { contentDescription = description }
      .drawWithCache {
        when {
          size.minDimension <= 0f -> {
            onDrawBehind {}
          }
          view == CassetteView.Top -> {
            drawTopView(
              measurer = measurer,
              label = label,
              tapeLength = tapeLength,
              nameStyle = nameStyle,
              printStyle = printStyle,
              sleeveColor = sleeveColor,
              shadowOffset = elevation.toPx(),
              shadowColor = shadowColor,
              reels = { ReelState(played().coerceIn(0f, 1f), runtime, winding) },
              nameReveal = nameReveal,
              renameGlyph = renameGlyph,
            )
          }
          else -> {
            drawSpineView(
              measurer = measurer,
              label = label,
              nameStyle = nameStyle,
              sleeveColor = sleeveColor,
              shadowOffset = elevation.toPx(),
              shadowColor = shadowColor,
            )
          }
        }
      },
  ) {
    if (renames && onLabelClick != null) {
      val rename = stringResource(Res.string.export_rename)
      Box(
        Modifier
          .within(CassetteFaceLabel)
          .semantics { contentDescription = rename }
          .clickable(role = Role.Button, onClick = onLabelClick),
      )
    }
  }
}

/** Fills [area] of the parent, which is given as fractions of the parent's width and height. */
private fun Modifier.within(area: Rect): Modifier =
  layout { measurable, constraints ->
    val width = constraints.maxWidth
    val height = constraints.maxHeight
    val placeable =
      measurable.measure(
        Constraints.fixed((area.width * width).roundToInt(), (area.height * height).roundToInt()),
      )
    layout(width, height) {
      placeable.place((area.left * width).roundToInt(), (area.top * height).roundToInt())
    }
  }

private class ReelState(
  val played: Float,
  val runtime: Duration,
  val winding: Boolean,
)

internal val SleeveColor.stripeAccent: Color
  get() = if (this == SleeveColor.Yellow) SleeveColor.Magenta.fill else SleeveColor.Yellow.fill

internal fun CacheDrawScope.measureLine(
  measurer: TextMeasurer,
  text: String,
  style: TextStyle,
  color: Color,
  sizePx: Float,
  maxWidthPx: Float,
): TextLayoutResult =
  measurer.measure(
    text = text,
    style =
      style.copy(
        color = color,
        fontSize = sizePx.toSp(),
        lineHeight = TextUnit.Unspecified,
      ),
    overflow = TextOverflow.Ellipsis,
    maxLines = 1,
    constraints = Constraints(maxWidth = maxWidthPx.roundToInt().coerceAtLeast(0)),
  )

/** The face label of the top view as fractions of the cassette's width and height. */
internal val CassetteFaceLabel: Rect =
  Rect(
    TopUnits.Label.left / TopUnits.Width,
    TopUnits.Label.top / TopUnits.Height,
    TopUnits.Label.right / TopUnits.Width,
    TopUnits.Label.bottom / TopUnits.Height,
  )

/** The top view is laid out on a grid of two units per millimetre: 374 by 206. */
private object TopUnits {
  const val Width = 374f
  const val Height = 206f
  const val Corner = 11f
  const val Outline = 4f
  const val UnitsPerMm = 22f / TapeReels.HubRadiusMm

  const val BevelY = 8f
  const val BevelInset = 16f
  const val BevelWidth = 2f

  val Label = Rect(40f, 14f, 334f, 76f)
  const val LabelCorner = 3f
  const val StripeHeight = 9f
  const val AccentHeight = 4f
  const val RuleY = 67f
  const val RuleInset = 12f
  const val RuleWidth = 1f
  const val RuleAlpha = 0.25f
  const val NameLeft = 54f
  const val NameCenterY = 49f
  const val NameSize = 27f
  const val NameGap = 10f
  const val PrintRight = 322f
  const val PrintTop = 30f
  const val PrintSize = 11f
  const val GlyphSize = 18f
  const val GlyphCenterY = 55f

  val Window = Rect(78f, 86f, 296f, 156f)
  const val WindowCorner = 6f
  const val WindowOutline = 2f
  val Divider = Rect(183f, 86f, 191f, 156f)
  val SupplyCenter = Offset(115f, 121f)
  val TakeUpCenter = Offset(259f, 121f)
  const val HubRadius = 22f
  const val PackEdgeWidth = 1.5f
  const val PackRingWidth = 1f
  val GlareStart = Offset(96f, 166f)
  val GlareEnd = Offset(146f, 76f)
  const val GlareWidth = 18f
  const val GlareSecondShift = 24f
  const val GlareSecondWidth = 5f

  val RibRows = listOf(98f, 108f, 118f, 128f, 138f)
  val RibColumns = listOf(14f to 32f, 342f to 360f)
  const val RibWidth = 3f

  val Screws = listOf(Offset(16f, 16f), Offset(358f, 16f), Offset(16f, 156f), Offset(358f, 156f))
  const val ScrewRadius = 4.5f
  const val ScrewSlot = 2.5f
  const val ScrewSlotWidth = 1f

  val Door = Rect(4f, 168f, 370f, 202f)
  const val DoorCorner = 8f
  const val DoorSeamWidth = 2f
  const val DoorLineY = 174f
  const val DoorLineInset = 12f
  const val DoorLineWidth = 1.5f
  val DoorArrow = listOf(Offset(187f, 198f), Offset(175f, 180f), Offset(199f, 180f))
}

private class TopArt {
  val shadow: Path =
    Path().apply {
      addRoundRect(
        RoundRect(
          Rect(0f, 0f, TopUnits.Width, TopUnits.Height),
          CornerRadius(TopUnits.Corner + TopUnits.Outline / 2),
        ),
      )
    }
  val body: Path =
    Path().apply {
      val inset = TopUnits.Outline / 2
      addRoundRect(
        RoundRect(
          Rect(inset, inset, TopUnits.Width - inset, TopUnits.Height - inset),
          CornerRadius(TopUnits.Corner),
        ),
      )
    }
  val label: Path =
    Path().apply { addRoundRect(RoundRect(TopUnits.Label, CornerRadius(TopUnits.LabelCorner))) }
  val window: Path =
    Path().apply { addRoundRect(RoundRect(TopUnits.Window, CornerRadius(TopUnits.WindowCorner))) }
  val door: Path =
    Path().apply {
      addRoundRect(
        RoundRect(
          rect = TopUnits.Door,
          bottomLeft = CornerRadius(TopUnits.DoorCorner),
          bottomRight = CornerRadius(TopUnits.DoorCorner),
        ),
      )
    }
  val arrow: Path = polygon(TopUnits.DoorArrow)
}

private fun polygon(points: List<Offset>): Path =
  Path().apply {
    moveTo(points.first().x, points.first().y)
    points.drop(1).forEach { lineTo(it.x, it.y) }
    close()
  }

private fun CacheDrawScope.drawTopView(
  measurer: TextMeasurer,
  label: String,
  tapeLength: String,
  nameStyle: TextStyle,
  printStyle: TextStyle,
  sleeveColor: SleeveColor,
  shadowOffset: Float,
  shadowColor: Color,
  reels: () -> ReelState,
  nameReveal: () -> Float,
  renameGlyph: VectorPainter?,
): DrawResult {
  val unit = size.width / TopUnits.Width
  val art = TopArt()
  val print =
    measureLine(
      measurer = measurer,
      text = tapeLength,
      style = printStyle,
      color = HardwareColors.labelPrint,
      sizePx = TopUnits.PrintSize * unit,
      maxWidthPx = TopUnits.Label.width * unit,
    )
  val name =
    measureLine(
      measurer = measurer,
      text = label,
      style = nameStyle,
      color = HardwareColors.marker,
      sizePx = TopUnits.NameSize * unit,
      maxWidthPx =
        (TopUnits.PrintRight - TopUnits.NameLeft - TopUnits.NameGap) * unit -
          maxOf(print.size.width.toFloat(), if (renameGlyph == null) 0f else TopUnits.GlyphSize * unit),
    )
  val glyphSize = Size(TopUnits.GlyphSize * unit, TopUnits.GlyphSize * unit)
  val glyphTint = ColorFilter.tint(HardwareColors.marker)

  return onDrawBehind {
    if (shadowOffset > 0f) {
      translate(shadowOffset, shadowOffset) {
        scale(unit, unit, pivot = Offset.Zero) { drawPath(art.shadow, shadowColor) }
      }
    }
    scale(unit, unit, pivot = Offset.Zero) {
      drawPath(art.body, HardwareColors.shell)
      drawShellDetails()
      drawDoor(art)
      drawFaceLabel(art, sleeveColor)
      drawReelWindow(art, reels())
      drawPath(art.body, HardwareColors.shellOutline, style = Stroke(TopUnits.Outline))
    }
    val nameLeft = TopUnits.NameLeft * unit
    val reveal = nameReveal().coerceIn(0f, 1f)
    clipRect(right = nameLeft + name.size.width * reveal) {
      drawText(
        name,
        topLeft = Offset(nameLeft, TopUnits.NameCenterY * unit - name.size.height / 2f),
      )
    }
    drawText(
      print,
      topLeft =
        Offset(
          TopUnits.PrintRight * unit - print.size.width,
          TopUnits.PrintTop * unit,
        ),
    )
    renameGlyph?.let { glyph ->
      translate(
        left = TopUnits.PrintRight * unit - glyphSize.width,
        top = TopUnits.GlyphCenterY * unit - glyphSize.height / 2f,
      ) {
        with(glyph) { draw(glyphSize, colorFilter = glyphTint) }
      }
    }
  }
}

private fun DrawScope.drawShellDetails() {
  drawLine(
    color = HardwareColors.shellRaised,
    start = Offset(TopUnits.BevelInset, TopUnits.BevelY),
    end = Offset(TopUnits.Width - TopUnits.BevelInset, TopUnits.BevelY),
    strokeWidth = TopUnits.BevelWidth,
    cap = StrokeCap.Round,
  )
  TopUnits.RibColumns.forEach { (left, right) ->
    TopUnits.RibRows.forEach { y ->
      drawLine(
        color = HardwareColors.shellDetail,
        start = Offset(left, y),
        end = Offset(right, y),
        strokeWidth = TopUnits.RibWidth,
        cap = StrokeCap.Round,
      )
    }
  }
  TopUnits.Screws.forEach { center ->
    drawCircle(HardwareColors.slot, TopUnits.ScrewRadius, center)
    drawLine(
      color = HardwareColors.shellDetail,
      start = center - Offset(TopUnits.ScrewSlot, 0f),
      end = center + Offset(TopUnits.ScrewSlot, 0f),
      strokeWidth = TopUnits.ScrewSlotWidth,
    )
    drawLine(
      color = HardwareColors.shellDetail,
      start = center - Offset(0f, TopUnits.ScrewSlot),
      end = center + Offset(0f, TopUnits.ScrewSlot),
      strokeWidth = TopUnits.ScrewSlotWidth,
    )
  }
}

private fun DrawScope.drawDoor(art: TopArt) {
  val door = TopUnits.Door
  drawPath(art.door, HardwareColors.shellRaised)
  drawLine(
    color = HardwareColors.seam,
    start = door.topLeft,
    end = door.topRight,
    strokeWidth = TopUnits.DoorSeamWidth,
  )
  drawLine(
    color = HardwareColors.shellDetail,
    start = Offset(door.left + TopUnits.DoorLineInset, TopUnits.DoorLineY),
    end = Offset(door.right - TopUnits.DoorLineInset, TopUnits.DoorLineY),
    strokeWidth = TopUnits.DoorLineWidth,
    cap = StrokeCap.Round,
  )
  drawPath(art.arrow, HardwareColors.shellEmboss)
}

private fun DrawScope.drawFaceLabel(
  art: TopArt,
  sleeveColor: SleeveColor,
) {
  val label = TopUnits.Label
  clipPath(art.label) {
    drawRect(HardwareColors.label, label.topLeft, label.size)
    drawRect(sleeveColor.fill, label.topLeft, label.size.copy(height = TopUnits.StripeHeight))
    drawRect(
      color = sleeveColor.stripeAccent,
      topLeft = label.topLeft + Offset(0f, TopUnits.StripeHeight),
      size = label.size.copy(height = TopUnits.AccentHeight),
    )
    drawLine(
      color = HardwareColors.marker,
      start = Offset(label.left + TopUnits.RuleInset, TopUnits.RuleY),
      end = Offset(label.right - TopUnits.RuleInset, TopUnits.RuleY),
      strokeWidth = TopUnits.RuleWidth,
      alpha = TopUnits.RuleAlpha,
    )
  }
}

private fun DrawScope.drawReelWindow(
  art: TopArt,
  reels: ReelState,
) {
  drawPath(art.window, HardwareColors.slot)
  clipPath(art.window) {
    drawReel(
      center = TopUnits.SupplyCenter,
      packRadius = TapeReels.supplyRadiusMm(reels.played) * TopUnits.UnitsPerMm,
      hubRadius = TopUnits.HubRadius,
      turns = TapeReels.supplyTurns(reels.played, reels.runtime),
      blurred = reels.winding,
      edgeWidth = TopUnits.PackEdgeWidth,
      ringWidth = TopUnits.PackRingWidth,
    )
    drawReel(
      center = TopUnits.TakeUpCenter,
      packRadius = TapeReels.takeUpRadiusMm(reels.played) * TopUnits.UnitsPerMm,
      hubRadius = TopUnits.HubRadius,
      turns = TapeReels.takeUpTurns(reels.played, reels.runtime),
      blurred = reels.winding,
      edgeWidth = TopUnits.PackEdgeWidth,
      ringWidth = TopUnits.PackRingWidth,
    )
    drawLine(
      color = HardwareColors.glare,
      start = TopUnits.GlareStart,
      end = TopUnits.GlareEnd,
      strokeWidth = TopUnits.GlareWidth,
    )
    drawLine(
      color = HardwareColors.glare,
      start = TopUnits.GlareStart + Offset(TopUnits.GlareSecondShift, 0f),
      end = TopUnits.GlareEnd + Offset(TopUnits.GlareSecondShift, 0f),
      strokeWidth = TopUnits.GlareSecondWidth,
    )
  }
  drawRect(HardwareColors.shell, TopUnits.Divider.topLeft, TopUnits.Divider.size)
  drawPath(art.window, HardwareColors.seam, style = Stroke(TopUnits.WindowOutline))
}
