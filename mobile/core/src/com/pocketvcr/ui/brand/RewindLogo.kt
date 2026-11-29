package com.pocketvcr.ui.brand

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.TextUnit
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Palette
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.designsystem.theme.colors
import com.pocketvcr.ui.hardware.television.noiseUnit
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

// The words are the brand: drawn, never translated.

private const val BigWord = "POCKETVCR"
private const val TopLeft = "BE KIND"
private const val TopRight = "REWIND"

private const val WidthShare = 0.82f
private const val HeightCap = 0.2f
private const val BaselineAt = 0.47f
private const val ProbeSize = 100f
private const val TopStroke = 0.07f
private const val Outline = 0.045f
private const val FaceShine = 0.55f

private const val StarCount = 90
private const val StarSeed = 7
private const val GlowAlpha = 0.55f
private const val GlowAt = 0.45f
private const val GlowReach = 0.6f
private const val TwinkleMillis = 300f
private const val TwinkleSpread = 40f
private const val NoiseStreaks = 26
private const val NoiseFieldMillis = 33f
private const val NoiseAlpha = 0.16f
private const val TrackingMillis = 3400f
private const val TrackingAlpha = 0.06f
private const val ScanlineAlpha = 0.08f
private const val BandEdgeAlpha = 0.9f
private const val MillisPerSecond = 1000f

// Small sizes are in hairlines, a third of Theme.borders.regular and the prototype's pixel on a phone. Large sizes
// are shares of the screen.
private const val HairlinesPerBorder = 3f
private const val TopStrokeLeast = 1.2f
private const val StreakLeast = 10f
private const val StreakReach = 60f
private const val TrackingHeight = 0.026f
private const val TrackingOverhang = 0.047f
private const val BandOvershoot = 0.047f

private val Night = Ground.Night.colors
private val InkDeep = Night.shadow
private val Glow = Night.surface
private val StarColor = Night.content
private val TopFrom = Night.secondary
private val TopTo = Night.primaryText

private val EchoColors = listOf(Palette.orange, Night.primaryText, Night.primary, Palette.teal, Night.secondary)

private val BandColors = EchoColors + Night.highlight

// size is in hairlines, drift in screen heights a second.
@Immutable
private class GroundStar(
  val x: Float,
  val y: Float,
  val size: Float,
  val drift: Float,
  val alpha: Float,
)

private val Stars =
  Random(StarSeed).let { random ->
    List(StarCount) {
      GroundStar(
        x = random.nextFloat(),
        y = random.nextFloat(),
        size = random.nextFloat() * 1.3f + 0.3f,
        drift = random.nextFloat() * 0.012f + 0.004f,
        alpha = random.nextFloat() * 0.6f + 0.3f,
      )
    }
  }

@Immutable
internal class RewindLogoLayouts(
  val big: TextLayoutResult,
  val left: TextLayoutResult,
  val right: TextLayoutResult,
  val size: Float,
  val x: Float,
  val baseline: Float,
  /**
   * Holds `Theme.borders.regular` in pixels.
   */
  val border: Float,
) {
  val hairline: Float get() = border / HairlinesPerBorder
  val width: Float get() = big.size.width.toFloat()
  val capHeight: Float get() = size * CapHeight
  val topSize: Float get() = size * TopSize
}

@Composable
internal fun rememberRewindLogoLayouts(
  widthPx: Int,
  heightPx: Int,
): RewindLogoLayouts {
  val measurer = rememberTextMeasurer()
  val density = LocalDensity.current
  val display = Theme.typography.display
  val border = with(density) { Theme.borders.regular.toPx() }
  return remember(measurer, density, display, border, widthPx, heightPx) {
    fun measure(
      text: String,
      sizePx: Float,
    ): TextLayoutResult {
      val style: TextStyle = display.copy(fontSize = with(density) { sizePx.toSp() }, lineHeight = TextUnit.Unspecified)
      return measurer.measure(text, style, softWrap = false, maxLines = 1)
    }
    val probe = measure(BigWord, ProbeSize).size.width.coerceAtLeast(1)
    val size = min(ProbeSize * widthPx * WidthShare / probe, heightPx * HeightCap).coerceAtLeast(1f)
    val big = measure(BigWord, size)
    RewindLogoLayouts(
      big = big,
      left = measure(TopLeft, size * TopSize),
      right = measure(TopRight, size * TopSize),
      size = size,
      x = (widthPx - big.size.width) / 2f,
      baseline = heightPx * BaselineAt,
      border = border,
    )
  }
}

/**
 * Draws the logo [t] milliseconds in.
 */
internal fun DrawScope.drawRewindLogo(
  layouts: RewindLogoLayouts,
  t: Float,
) {
  drawTopLine(layouts, t)
  if (frontAlpha(t) <= 0f) return
  val capHeight = layouts.capHeight
  val outline = Stroke(width = layouts.size * Outline, join = StrokeJoin.Round)
  for (index in Echoes - 1 downTo 0) {
    val alpha = echoAlpha(index, t)
    if (alpha > 0f) {
      smeared(layouts, outline, t, alpha, EchoColors[index]) { capHeight * echoOffset(index, it) }
    }
  }
  smeared(layouts, outline, t, frontAlpha(t), Palette.goldShade) { capHeight * frontOffset(it) }
  val gloss = shine(t)
  if (gloss > 0f) {
    val baseline = layouts.big.firstBaseline
    val face =
      Brush.verticalGradient(
        0f to Palette.yellowLight,
        FaceShine to Night.highlight,
        1f to Palette.goldShade,
        startY = baseline - capHeight,
        endY = baseline,
      )
    stamp(layouts, outline, capHeight * frontOffset(t), gloss) { topLeft, alpha ->
      drawText(layouts.big, brush = face, topLeft = topLeft, alpha = alpha, drawStyle = Fill)
    }
  }
}

private fun DrawScope.drawTopLine(
  layouts: RewindLogoLayouts,
  t: Float,
) {
  val alpha = topAlpha(t)
  if (alpha <= 0f) return
  val topSize = layouts.topSize
  val stroke = Stroke(width = max(TopStrokeLeast * layouts.hairline, topSize * TopStroke), join = StrokeJoin.Round)
  val width = layouts.width
  val baseline = layouts.baseline - layouts.capHeight - layouts.size * TopRaise
  val leftWidth =
    layouts.left.size.width
      .toFloat()
  val rightWidth =
    layouts.right.size.width
      .toFloat()
  val colors = listOf(TopFrom, TopTo)
  // Each word's gradient is in its own coordinates, placed so the two read as one line across the big word.
  drawText(
    layouts.left,
    brush = Brush.horizontalGradient(colors, startX = 0f, endX = width),
    topLeft = Offset(layouts.x, baseline - layouts.left.firstBaseline),
    alpha = alpha,
    drawStyle = stroke,
  )
  drawText(
    layouts.right,
    brush = Brush.horizontalGradient(colors, startX = rightWidth - width, endX = rightWidth),
    topLeft = Offset(layouts.x + width - rightWidth, baseline - layouts.right.firstBaseline),
    alpha = alpha,
    drawStyle = stroke,
  )
  if (glyphOn(t)) {
    val height = topSize * GlyphHeight
    val half = height * GlyphWidth / 2f
    val centerX = layouts.x + leftWidth + (width - leftWidth - rightWidth) / 2f
    val centerY = baseline - topSize * GlyphLift
    val glyph =
      Path().apply {
        for (middle in listOf(centerX - half, centerX + half)) {
          moveTo(middle + half, centerY - height / 2f)
          lineTo(middle - half, centerY)
          lineTo(middle + half, centerY + height / 2f)
          close()
        }
      }
    drawPath(
      glyph,
      brush = Brush.horizontalGradient(colors, startX = layouts.x, endX = layouts.x + width),
      alpha = alpha,
      style = stroke,
    )
  }
}

private inline fun DrawScope.stamp(
  layouts: RewindLogoLayouts,
  outline: Stroke,
  offset: Float,
  alpha: Float,
  fill: DrawScope.(topLeft: Offset, alpha: Float) -> Unit,
) {
  val topLeft = Offset(layouts.x, layouts.baseline + offset - layouts.big.firstBaseline)
  drawText(layouts.big, color = InkDeep, topLeft = topLeft, alpha = alpha, drawStyle = outline)
  fill(topLeft, alpha)
}

// Draws the layer again along the path it covered in the last SmearMillis, as a blur filter is not used.
private inline fun DrawScope.smeared(
  layouts: RewindLogoLayouts,
  outline: Stroke,
  t: Float,
  alpha: Float,
  color: Color,
  offsetAt: (Float) -> Float,
) {
  val now = offsetAt(t)
  val then = offsetAt(t - SmearMillis)
  val copies = smearSamples(abs(then - now) / layouts.hairline)
  for (copy in copies - 1 downTo 0) {
    val offset = now + (then - now) * copy / copies
    stamp(layouts, outline, offset, alpha * if (copy == 0) 1f else SmearAlpha) { topLeft, a ->
      drawText(layouts.big, color = color, topLeft = topLeft, alpha = a, drawStyle = Fill)
    }
  }
}

/**
 * Draws the ground [t] milliseconds in.
 */
internal fun DrawScope.drawStarfield(
  layouts: RewindLogoLayouts,
  t: Float,
) {
  val hairline = layouts.hairline
  drawRect(InkDeep)
  drawRect(
    Brush.radialGradient(
      listOf(Glow.copy(alpha = GlowAlpha), InkDeep.copy(alpha = 0f)),
      center = Offset(size.width / 2f, size.height * GlowAt),
      radius = size.height * GlowReach,
    ),
  )
  val seconds = t / MillisPerSecond
  for (star in Stars) {
    val side = star.size * hairline
    drawRect(
      StarColor,
      topLeft = Offset(star.x * size.width, ((star.y + seconds * star.drift) % 1f) * size.height),
      size = Size(side, side),
      alpha = star.alpha * (0.7f + 0.3f * sin(t / TwinkleMillis + star.x * TwinkleSpread)),
    )
  }
  // Seeded by the field, so a frozen frame draws the same streaks every time.
  val field = floor(t / NoiseFieldMillis).toInt()
  repeat(NoiseStreaks) { streak ->
    drawRect(
      if (noiseUnit(field, streak, 1) < 0.5f) StarColor else TopFrom,
      topLeft = Offset(noiseUnit(field, streak, 2) * size.width, noiseUnit(field, streak, 3) * size.height),
      size = Size((StreakLeast + noiseUnit(field, streak, 4) * StreakReach) * hairline, hairline),
      alpha = noiseUnit(field, streak, 0) * NoiseAlpha,
    )
  }
  val overhang = TrackingOverhang * size.height
  val bandTop = ((t / TrackingMillis) % 1f) * (size.height + 2 * overhang) - overhang
  drawRect(StarColor, Offset(0f, bandTop), Size(size.width, TrackingHeight * size.height), alpha = TrackingAlpha)
}

internal fun DrawScope.drawScanlines(layouts: RewindLogoLayouts) {
  val gap = layouts.border
  val line = layouts.hairline
  var y = 0f
  while (y < size.height) {
    drawRect(Palette.black, Offset(0f, y), Size(size.width, line), alpha = ScanlineAlpha)
    y += gap
  }
}

/**
 * Draws the hand-off [t] milliseconds in.
 */
internal fun DrawScope.drawHandOff(
  layouts: RewindLogoLayouts,
  t: Float,
) {
  if (t < SplashMillis) return
  val overshoot = BandOvershoot * size.height
  val edge = layouts.border
  BandColors.forEachIndexed { index, color ->
    val top = size.height - bandProgress(index, t) * (size.height + overshoot)
    drawRect(color, Offset(0f, top), Size(size.width, size.height + overshoot))
    drawRect(InkDeep, Offset(0f, top), Size(size.width, edge), alpha = BandEdgeAlpha)
  }
}
