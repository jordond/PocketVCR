package com.pocketvcr.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.ui.ktx.rememberLoopPhase
import com.pocketvcr.ui.theme.Theme
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sign

/** The lines of one field of a VHS picture. Jitter is counted in these. */
internal const val PictureLines = 240

private const val FieldsPerSecond = 30
private const val MillisPerSecond = 1000

/** A 2-head deck in SP: 8 to 12 percent of the picture height. */
private const val TwoHeadThickness = 0.10f
private const val SearchDrift = 0.03f
private const val SearchJitterLines = 2
private const val PauseBarOffset = 0.3f
private const val PauseJitterLines = 3
private const val ScrambleBars = 4
private const val ScrambleThickness = 0.16f
private const val ScrambleJitterLines = 6
private const val ScrambleRoll = 1.2f
private const val LockInBars = 2
private const val LockInThickness = 0.14f
private const val LockInJitterLines = 4
private const val LockInRoll = 1.6f

private const val StreakLines = 2
private const val MinStreak = 0.01f
private const val MaxStreak = 0.12f
private const val MinStreakAlpha = 0.35f

/**
 * The noise bars a 2-head deck shows when its heads cross tracks they cannot read
 * (docs/vcr-spec.md, "Picture search"). Positions and sizes are shares of the picture height.
 */
@Immutable
data class NoiseBars(
  val count: Int,
  val thickness: Float,
  /** Each bar is displaced by up to this many lines, anew every field. */
  val jitterLines: Int,
  /** How far the bars travel down the picture, in picture heights per second. Negative is up. */
  val drift: Float = 0f,
  /** Where the evenly spaced bars sit before they have drifted. */
  val offset: Float = 0f,
) {
  init {
    require(count > 0) { "count is $count" }
  }

  /** The middle of bar [index] once the bars have [travelled], wrapped into the picture. */
  fun center(
    index: Int,
    travelled: Float,
  ): Float = ((index + HalfBar) / count + offset + travelled).mod(1f)

  /** The top edge of bar [index] in [field], with its jitter. It can lie above the picture. */
  fun top(
    index: Int,
    travelled: Float,
    field: Int,
  ): Float = center(index, travelled) - thickness / 2 + jitter(index, field).toFloat() / PictureLines

  fun jitter(
    index: Int,
    field: Int,
  ): Int = noiseHash(index, field, JitterSalt).mod(2 * jitterLines + 1) - jitterLines

  companion object {
    private const val HalfBar = 0.5f
    private const val JitterSalt = 7

    /** One bar that holds its place and shivers by a line. */
    val Pause =
      NoiseBars(count = 1, thickness = TwoHeadThickness, jitterLines = PauseJitterLines, offset = PauseBarOffset)

    /** The servo re-locking on the way into and out of picture search: heavier noise that rolls. */
    val Scramble =
      NoiseBars(
        count = ScrambleBars,
        thickness = ScrambleThickness,
        jitterLines = ScrambleJitterLines,
        drift = ScrambleRoll,
      )

    /** Play locking in: two bars of noise that roll down and off the picture. */
    val LockIn =
      NoiseBars(count = LockInBars, thickness = LockInThickness, jitterLines = LockInJitterLines, drift = LockInRoll)

    /** The bars of picture search at a signed [rate], or null at a rate that crosses no track. */
    fun search(rate: Float): NoiseBars? {
      val count = searchBarCount(rate)
      if (count == 0) return null
      return NoiseBars(
        count = count,
        thickness = TwoHeadThickness,
        jitterLines = SearchJitterLines,
        drift = SearchDrift * rate.sign,
      )
    }

    /** `(n - 1) / 2` bars forwards and `(n + 1) / 2` in reverse, which is why search speeds are odd. */
    fun searchBarCount(rate: Float): Int {
      val speed = abs(rate)
      val bars = if (rate < 0f) (speed + 1f) / 2f else (speed - 1f) / 2f
      return bars.roundToInt().coerceAtLeast(0)
    }
  }
}

/**
 * [bars] drawn over the picture it is placed on. Compose content draws above the video surface on
 * every platform, so opaque bars over the picture look like bars in it. Everything that
 * moves is read in the draw phase.
 */
@Composable
fun NoiseBarOverlay(
  bars: NoiseBars,
  modifier: Modifier = Modifier,
) {
  val phase = rememberLoopPhase(MillisPerSecond, label = "noise field")
  // Bars that hold their place change with the field alone, so they are drawn again for each field and not for each frame.
  val field by remember(phase) { derivedStateOf { (phase.value * FieldsPerSecond).toInt() } }
  val drift by rememberLoopPhase(bars.driftCycleMillis, label = "noise drift")

  Spacer(
    modifier.drawBehind {
      val fieldIndex = field
      val travelled = if (bars.drift == 0f) 0f else drift * bars.drift.sign
      val height = bars.thickness * size.height
      clipRect {
        repeat(bars.count) { index ->
          val top = bars.top(index, travelled, fieldIndex) * size.height
          val seed = noiseHash(index, fieldIndex, 0)
          drawNoiseBar(top, height, seed)
          when {
            top < 0f -> drawNoiseBar(top + size.height, height, seed)
            top + height > size.height -> drawNoiseBar(top - size.height, height, seed)
          }
        }
      }
    },
  )
}

/** One trip of the whole picture height, so the loop ends where it began. */
private val NoiseBars.driftCycleMillis: Int
  get() = if (drift == 0f) MillisPerSecond else (MillisPerSecond / abs(drift)).roundToInt()

/** High-contrast horizontal streaks with no colour, different in every field. */
internal fun DrawScope.drawNoiseBar(
  top: Float,
  height: Float,
  seed: Int,
) {
  drawRect(HardwareColors.noiseGround, Offset(0f, top), Size(size.width, height))
  val rowHeight = size.height / PictureLines * StreakLines
  repeat(streakRows(height, rowHeight)) { row ->
    val y = top + row * rowHeight
    val streakHeight = min(rowHeight, top + height - y)
    var x = -noiseUnit(seed, row, 0) * MaxStreak * size.width
    var streak = 0
    while (x < size.width) {
      streak++
      val length = (MinStreak + noiseUnit(seed, row, streak) * (MaxStreak - MinStreak)) * size.width
      if (streak % 2 == 0) {
        drawRect(
          color = HardwareColors.noiseStreak,
          topLeft = Offset(x, y),
          size = Size(length, streakHeight),
          alpha = MinStreakAlpha + noiseUnit(seed, row, -streak) * (1f - MinStreakAlpha),
        )
      }
      x += length
    }
  }
}

/**
 * How many rows of streaks fill a bar [height] tall. None for a picture with no height yet, whose
 * rows have none either: a bar cannot be divided by them, and a count of infinitely many would
 * never end.
 */
internal fun streakRows(
  height: Float,
  rowHeight: Float,
): Int = if (rowHeight > 0f && height > 0f && height.isFinite()) ceil(height / rowHeight).toInt() else 0

private const val HashA = 374761393
private const val HashB = 668265263
private const val HashC = 1274126177
private const val HashD = 1103515245
private const val UnitMask = 0xFFFF

/** The same on every platform and in every run, so the noise needs no state and tests can pin it. */
internal fun noiseHash(
  a: Int,
  b: Int,
  c: Int,
): Int {
  var hash = a * HashA + b * HashB + c * HashD
  hash = (hash xor (hash ushr 13)) * HashC
  return hash xor (hash ushr 16)
}

internal fun noiseUnit(
  a: Int,
  b: Int,
  c: Int,
): Float = (noiseHash(a, b, c) and UnitMask).toFloat() / UnitMask

private class NoiseBarsProvider : PreviewParameterProvider<NoiseBars> {
  override val values =
    sequenceOf(
      NoiseBars.Pause,
      NoiseBars.LockIn,
      NoiseBars.Scramble,
      checkNotNull(NoiseBars.search(5f)),
      checkNotNull(NoiseBars.search(-7f)),
    )
}

@Preview(widthDp = 320)
@Composable
private fun NoiseBarOverlayPreview(
  @PreviewParameter(NoiseBarsProvider::class) bars: NoiseBars,
) {
  Theme {
    Box(Modifier.background(Theme.colors.ground).padding(Theme.spacing.md)) {
      Box(Modifier.fillMaxWidth().aspectRatio(4f / 3f).background(Theme.colors.secondary)) {
        NoiseBarOverlay(bars, Modifier.matchParentSize())
      }
    }
  }
}
