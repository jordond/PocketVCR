package com.pocketvcr.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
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
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.cassette_description
import com.pocketvcr.resources.cassette_tape_length
import com.pocketvcr.resources.cassette_tape_speed
import com.pocketvcr.resources.export_rename
import com.pocketvcr.ui.icons.Icons
import com.pocketvcr.ui.ktx.MotionClock
import com.pocketvcr.ui.locals.LocalMotionClock
import com.pocketvcr.ui.locals.LocalReducedMotion
import com.pocketvcr.ui.theme.SleeveColor
import com.pocketvcr.ui.theme.Theme
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.withTimeoutOrNull
import org.jetbrains.compose.resources.stringResource
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

private const val HalfTurnDegrees = 180f

enum class CassetteView(
  internal val aspectRatio: Float,
) {
  Top(187f / 103f),
  Spine(187f / 25f),
}

/**
 * What a mechanism does to a cassette's reels apart from playing it. Each is read while drawing.
 *
 * [wound] is how much of the tape is in the cassette yet, from 0 to 1, for a tape that is still
 * being made. [supplyTurns] and [takeUpTurns] are turns added to each hub, which is how a deck's
 * spindles engage the hubs and how it threads the tape.
 */
@Immutable
class CassetteReels(
  val wound: () -> Float = { 1f },
  val supplyTurns: () -> Float = { 0f },
  val takeUpTurns: () -> Float = { 0f },
) {
  companion object {
    val Resting = CassetteReels()
  }
}

/**
 * A VHS cassette, drawn in vectors so it scales and animates. [CassetteView.Top] is the
 * cassette seen from above with the door edge at the bottom, which is the edge that enters the
 * deck. [CassetteView.Spine] is the rear edge, which the label maker shows.
 *
 * [played] is the fraction of the tape that has passed and is read while drawing, so a moving
 * position redraws the reels without recomposing. The hubs turn as [played] moves, at the speed a
 * tape of [runtime] would turn them, spinning up and braking as a mechanism does, and their teeth
 * smear into a ring at speed. With reduced motion the packs still resize and the hubs do
 * not turn. [reels] is what a deck or the takeover adds to that.
 *
 * [seated] is for a cassette in the deck's well, whose outline is lighter so that it reads against
 * the well. [lift] scales the offset shadow of [elevation] and is read while drawing, for a
 * cassette that is lowered onto something. [turned] is the degrees its caller has turned the top
 * view by, read while drawing, so that the shadow still falls down and to the right. [nameReveal] is
 * how much of the name has been written on the face label, from 0 to 1, line by line, and is read
 * while drawing.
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
  reels: CassetteReels = CassetteReels.Resting,
  seated: Boolean = false,
  elevation: Dp = Theme.elevation.none,
  shadowColor: Color = Theme.colors.primary,
  lift: () -> Float = { 1f },
  turned: () -> Float = { 0f },
  nameReveal: () -> Float = { 1f },
  onLabelClick: (() -> Unit)? = null,
) {
  val description = stringResource(Res.string.cassette_description, label)
  val tapeLength = stringResource(Res.string.cassette_tape_length)
  val tapeSpeed = stringResource(Res.string.cassette_tape_speed)
  val measurer = rememberTextMeasurer()
  val nameStyle = Theme.typography.hand
  val printStyle = Theme.typography.caption
  val renames = onLabelClick != null && view == CassetteView.Top
  val renameGlyph = if (renames) rememberVectorPainter(Icons.Rename) else null
  val clock = LocalMotionClock.current
  val still = LocalReducedMotion.current
  val motion = remember { ReelMotion() }
  val position by rememberUpdatedState(played)

  if (view == CassetteView.Top && !still) {
    LaunchedEffect(clock) {
      snapshotFlow { position() }.collectLatest {
        withTimeoutOrNull(ReelMotion.SettleMillis.milliseconds) { clock.animateLoop() }
      }
    }
  }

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
              print = tapeLength to tapeSpeed,
              nameStyle = nameStyle,
              printStyle = printStyle,
              sleeveColor = sleeveColor,
              outline = if (seated) HardwareColors.shellRaised else HardwareColors.shellOutline,
              shadowOffset = elevation.toPx(),
              shadowColor = shadowColor,
              lift = lift,
              turned = turned,
              tape = TapeInView(played, runtime, reels, motion, clock, still),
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
    if (renames) {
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

/** The tape as the top view draws it: where it is, and what turns its hubs. */
private class TapeInView(
  val played: () -> Float,
  val runtime: Duration,
  val reels: CassetteReels,
  val motion: ReelMotion,
  val clock: MotionClock,
  val still: Boolean,
) {
  /**
   * Moves the hubs on to this frame. The clock is read only while the hubs are moving, so a
   * cassette at rest is not redrawn by a clock that runs for something else.
   */
  fun advance(position: Float) {
    if (still || (motion.resting && !motion.moved(position, runtime))) return
    motion.advance(clock.nowMillis, position, runtime, eased = !clock.frozen && !clock.holdsLoops)
  }
}

/**
 * The colour of the thin line beside a stripe in this colour: yellow, or magenta beside a colour
 * that yellow would not show against.
 */
internal val SleeveColor.accent: SleeveColor
  get() =
    when (this) {
      SleeveColor.Yellow, SleeveColor.Orange, SleeveColor.Lime -> SleeveColor.Magenta
      SleeveColor.Magenta, SleeveColor.Teal, SleeveColor.InkSoft -> SleeveColor.Yellow
    }

internal val SleeveColor.stripeAccent: Color
  get() = accent.fill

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

/**
 * The name on the face label. A name that fits on one line is written large. A longer one is
 * written smaller on two lines, smaller again if it needs it, and at the smallest size it ends in
 * an ellipsis.
 */
private fun CacheDrawScope.measureName(
  measurer: TextMeasurer,
  text: String,
  style: TextStyle,
  unit: Float,
  maxWidthPx: Float,
): TextLayoutResult {
  val constraints = Constraints(maxWidth = maxWidthPx.roundToInt().coerceAtLeast(0))
  val layouts =
    TopUnits.NameSizes.asSequence().map { size ->
      measurer.measure(
        text = text,
        style =
          style.copy(
            color = HardwareColors.marker,
            fontSize = (size * unit).toSp(),
            lineHeight = (size * TopUnits.NameLineRatio * unit).toSp(),
          ),
        overflow = TextOverflow.Ellipsis,
        maxLines = TopUnits.NameLines,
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

/**
 * How much of each line of a name is written when [reveal] of the whole name is, from 0 to 1. The
 * name is written line by line, at one speed, so a short second line takes less time than the first.
 */
internal fun lineReveal(
  widths: List<Float>,
  reveal: Float,
): List<Float> {
  val written = reveal.coerceIn(0f, 1f) * widths.sum()
  var before = 0f
  return widths.map { width ->
    (written - before).coerceIn(0f, width).also { before += width }
  }
}

/**
 * Where a shadow [raised] pixels down and to the right on the screen is, in the coordinates of a
 * cassette that has been turned by [degrees].
 */
internal fun shadowCast(
  raised: Float,
  degrees: Float,
): Offset {
  if (degrees == 0f) return Offset(raised, raised)
  val back = -degrees * (PI.toFloat() / HalfTurnDegrees)
  return Offset(raised * (cos(back) - sin(back)), raised * (sin(back) + cos(back)))
}

/** The face label of the top view as fractions of the cassette's width and height. */
internal val CassetteFaceLabel: Rect =
  Rect(
    TopUnits.Label.left / TopUnits.Width,
    TopUnits.Label.top / TopUnits.Height,
    TopUnits.Label.right / TopUnits.Width,
    TopUnits.Label.bottom / TopUnits.Height,
  )

/** The centres of the two hubs of the top view as fractions of the cassette's width and height. */
internal val CassetteHubs: Pair<Offset, Offset> =
  Offset(TopUnits.SupplyCenter.x / TopUnits.Width, TopUnits.SupplyCenter.y / TopUnits.Height) to
    Offset(TopUnits.TakeUpCenter.x / TopUnits.Width, TopUnits.TakeUpCenter.y / TopUnits.Height)

/** The radius of the corner of the top view, as a fraction of the cassette's width. */
internal const val CassetteCorner: Float = TopUnits.Corner / TopUnits.Width

/** The top view is laid out on a grid of two units per millimetre: 374 by 206. The app icons are drawn on it too. */
internal object TopUnits {
  const val Width = 374f
  const val Height = 206f
  const val Corner = 13f
  const val Outline = 4f

  const val BevelY = 9f
  const val BevelInset = 16f
  const val BevelWidth = 2f

  val Label = Rect(108f, 40f, 266f, 134f)
  const val LabelCorner = 3f
  const val PrintRow = 13f
  const val PrintInset = 10f
  const val PrintSize = 8f
  const val SleeveLine = 1.5f
  const val NameLeft = 12f
  const val NameTop = 22f
  const val NameWidth = 136f
  val NameSizes = listOf(22f, 19f, 16f)
  const val NameLineRatio = 24f / 22f
  const val NameLines = 2
  const val RuleY = 45.5f
  const val RuleInset = 10f
  const val RuleWidth = 1f
  const val RuleAlpha = 0.25f
  const val AccentTop = 72f
  const val AccentHeight = 4f
  const val StripeTop = 76f
  const val GlyphSize = 16f
  const val GlyphGap = 6f
  const val GlyphCenterY = 34f

  val SupplyWindow = Rect(12f, 40f, 96f, 134f)
  val TakeUpWindow = Rect(278f, 40f, 362f, 134f)
  const val WindowOuterCorner = 28f
  const val WindowInnerCorner = 5f
  const val WindowRing = 2f
  val SupplyCenter = Offset(80f, 87f)
  val TakeUpCenter = Offset(294f, 87f)
  const val HubRadius = 19f
  const val UnitsPerMm = 66f / TapeReels.FullRadiusMm
  const val PackEdgeWidth = 1.5f
  val SupplyTicks = listOf(19f, 24f, 29f, 34f)
  val TakeUpTicks = listOf(338.5f, 343.5f, 348.5f, 353.5f)
  const val TickWidth = 1.5f
  const val TickHeight = 6f
  const val GlareWidth = 14f
  val GlareReach = Offset(37.6f, -70.6f)
  val SupplyGlare = Offset(35f, 90f)
  val TakeUpGlare = Offset(329f, 90f)

  val Ribs = listOf(142f, 147f, 152f, 157f, 162f)
  const val RibLeft = 15f
  const val RibRight = 359f
  const val RibWidth = 2f

  val Door = Rect(4f, 168f, 370f, 202f)
  const val DoorCorner = 8f
  const val DoorSeamWidth = 2f
  const val DoorLineY = 174.75f
  const val DoorLineInset = 12f
  const val DoorLineWidth = 1.5f
  val DoorArrow = listOf(Offset(187f, 198f), Offset(175f, 180f), Offset(199f, 180f))
}

internal class TopArt {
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
  val supplyWindow: Path = window(TopUnits.SupplyWindow, outerAtLeft = true, grow = 0f)
  val supplyRing: Path = window(TopUnits.SupplyWindow, outerAtLeft = true, grow = TopUnits.WindowRing / 2)
  val takeUpWindow: Path = window(TopUnits.TakeUpWindow, outerAtLeft = false, grow = 0f)
  val takeUpRing: Path = window(TopUnits.TakeUpWindow, outerAtLeft = false, grow = TopUnits.WindowRing / 2)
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

/** A D-shaped reel window: rounded towards the cassette's side and nearly square towards its label. */
internal fun window(
  rect: Rect,
  outerAtLeft: Boolean,
  grow: Float,
): Path {
  val outer = CornerRadius(TopUnits.WindowOuterCorner + grow)
  val inner = CornerRadius(TopUnits.WindowInnerCorner + grow)
  val left = if (outerAtLeft) outer else inner
  val right = if (outerAtLeft) inner else outer
  return Path().apply {
    addRoundRect(
      RoundRect(rect = rect.inflate(grow), topLeft = left, topRight = right, bottomRight = right, bottomLeft = left),
    )
  }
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
): DrawResult {
  val unit = size.width / TopUnits.Width
  val art = TopArt()
  val printWidth = (TopUnits.Label.width - 2 * TopUnits.PrintInset) * unit
  val prints =
    listOf(print.first, print.second).map {
      measureLine(measurer, it, printStyle, HardwareColors.labelPrint, TopUnits.PrintSize * unit, printWidth)
    }
  val glyphRoom = if (renameGlyph == null) 0f else TopUnits.GlyphSize + TopUnits.GlyphGap
  val name = measureName(measurer, label, nameStyle, unit, (TopUnits.NameWidth - glyphRoom) * unit)
  val nameAt = Offset((TopUnits.Label.left + TopUnits.NameLeft) * unit, (TopUnits.Label.top + TopUnits.NameTop) * unit)
  val lineWidths = List(name.lineCount) { name.getLineRight(it) - name.getLineLeft(it) }
  val glyphSize = Size(TopUnits.GlyphSize * unit, TopUnits.GlyphSize * unit)
  val glyphTint = ColorFilter.tint(HardwareColors.marker)

  return onDrawBehind {
    val raised = shadowOffset * lift().coerceIn(0f, 1f)
    if (raised > 0f) {
      val cast = shadowCast(raised, turned())
      translate(cast.x, cast.y) {
        scale(unit, unit, pivot = Offset.Zero) { drawPath(art.shadow, shadowColor) }
      }
    }
    val position = tape.played().coerceIn(0f, 1f)
    tape.advance(position)
    scale(unit, unit, pivot = Offset.Zero) {
      drawPath(art.body, HardwareColors.shell)
      drawShellDetails()
      drawDoor(art)
      drawFaceLabel(art, sleeveColor)
      drawReelWindows(art, tape, position)
      drawPath(art.body, outline, style = Stroke(TopUnits.Outline))
    }
    drawName(name, nameAt, lineWidths, nameReveal().coerceIn(0f, 1f))
    val printTop = TopUnits.Label.top * unit + (TopUnits.PrintRow * unit - prints.first().size.height) / 2f
    drawText(prints.first(), topLeft = Offset((TopUnits.Label.left + TopUnits.PrintInset) * unit, printTop))
    drawText(
      prints.last(),
      topLeft = Offset((TopUnits.Label.right - TopUnits.PrintInset) * unit - prints.last().size.width, printTop),
    )
    renameGlyph?.let { glyph ->
      translate(
        left = (TopUnits.Label.right - TopUnits.PrintInset) * unit - glyphSize.width,
        top = (TopUnits.Label.top + TopUnits.GlyphCenterY) * unit - glyphSize.height / 2f,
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
    start = Offset(TopUnits.BevelInset, TopUnits.BevelY),
    end = Offset(TopUnits.Width - TopUnits.BevelInset, TopUnits.BevelY),
    strokeWidth = TopUnits.BevelWidth,
    cap = StrokeCap.Round,
  )
  TopUnits.Ribs.forEach { y ->
    drawLine(
      color = HardwareColors.shellDetail,
      start = Offset(TopUnits.RibLeft, y),
      end = Offset(TopUnits.RibRight, y),
      strokeWidth = TopUnits.RibWidth,
      cap = StrokeCap.Round,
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
    drawRect(
      color = sleeveColor.fill,
      topLeft = label.topLeft + Offset(0f, TopUnits.PrintRow),
      size = label.size.copy(height = TopUnits.SleeveLine),
    )
    drawLine(
      color = HardwareColors.marker,
      start = Offset(label.left + TopUnits.RuleInset, label.top + TopUnits.RuleY),
      end = Offset(label.right - TopUnits.RuleInset, label.top + TopUnits.RuleY),
      strokeWidth = TopUnits.RuleWidth,
      alpha = TopUnits.RuleAlpha,
    )
    drawRect(
      color = sleeveColor.stripeAccent,
      topLeft = label.topLeft + Offset(0f, TopUnits.AccentTop),
      size = label.size.copy(height = TopUnits.AccentHeight),
    )
    drawRect(
      color = sleeveColor.fill,
      topLeft = label.topLeft + Offset(0f, TopUnits.StripeTop),
      size = label.size.copy(height = label.height - TopUnits.StripeTop),
    )
  }
}

private fun DrawScope.drawReelWindows(
  art: TopArt,
  tape: TapeInView,
  position: Float,
) {
  val wound = tape.reels.wound().coerceIn(0f, 1f)
  val blur = if (tape.still) 0f else tape.motion.blur
  drawReelWindow(
    window = art.supplyWindow,
    ring = art.supplyRing,
    center = TopUnits.SupplyCenter,
    packRadius = TapeReels.packRadiusMm((1f - position) * wound) * TopUnits.UnitsPerMm,
    turns = if (tape.still) 0f else tape.motion.supplyTurns + tape.reels.supplyTurns(),
    blur = blur,
    ticks = TopUnits.SupplyTicks,
    glare = TopUnits.SupplyGlare,
  )
  drawReelWindow(
    window = art.takeUpWindow,
    ring = art.takeUpRing,
    center = TopUnits.TakeUpCenter,
    packRadius = TapeReels.packRadiusMm(position * wound) * TopUnits.UnitsPerMm,
    turns = if (tape.still) 0f else tape.motion.takeUpTurns + tape.reels.takeUpTurns(),
    blur = blur,
    ticks = TopUnits.TakeUpTicks,
    glare = TopUnits.TakeUpGlare,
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
      hubRadius = TopUnits.HubRadius,
      turns = turns,
      blur = blur,
      edgeWidth = TopUnits.PackEdgeWidth,
    )
    ticks.forEach { left ->
      drawRect(
        color = HardwareColors.hub,
        topLeft = Offset(left, center.y - TopUnits.TickHeight / 2),
        size = Size(TopUnits.TickWidth, TopUnits.TickHeight),
      )
    }
    drawLine(
      color = HardwareColors.glare,
      start = glare - TopUnits.GlareReach,
      end = glare + TopUnits.GlareReach,
      strokeWidth = TopUnits.GlareWidth,
    )
  }
  drawPath(ring, HardwareColors.shellRaised, style = Stroke(TopUnits.WindowRing))
}

private class SleeveColorProvider : PreviewParameterProvider<SleeveColor> {
  override val values = SleeveColor.entries.asSequence()
}

@Preview(widthDp = 320)
@Composable
private fun CassettePreview(
  @PreviewParameter(SleeveColorProvider::class) sleeveColor: SleeveColor,
) {
  Theme {
    Box(
      Modifier
        .background(Theme.colors.ground)
        .padding(Theme.spacing.md),
    ) {
      Cassette(
        label = "Summer 1994",
        sleeveColor = sleeveColor,
        played = { 0.4f },
        elevation = Theme.elevation.md,
      )
    }
  }
}

@Preview(widthDp = 320)
@Composable
private fun CassetteRenamePreview() {
  Theme {
    Box(
      Modifier
        .background(Theme.colors.ground)
        .padding(Theme.spacing.md),
    ) {
      Cassette(
        label = "Summer 1994",
        sleeveColor = SleeveColor.Magenta,
        elevation = Theme.elevation.md,
        onLabelClick = {},
      )
    }
  }
}

@Preview(widthDp = 320)
@Composable
private fun CassetteSpinePreview(
  @PreviewParameter(SleeveColorProvider::class) sleeveColor: SleeveColor,
) {
  Theme {
    Box(
      Modifier
        .background(Theme.colors.ground)
        .padding(Theme.spacing.md),
    ) {
      Cassette(
        label = "Summer 1994",
        sleeveColor = sleeveColor,
        view = CassetteView.Spine,
        elevation = Theme.elevation.sm,
      )
    }
  }
}
