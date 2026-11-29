package com.pocketvcr.ui.brand

import kotlin.math.floor
import kotlin.math.min
import kotlin.math.pow

// Times are milliseconds since the logo began, lengths are sizes of the big word unless named. Keep these in step
// with site/src/scripts/rewind-logo.ts: the same names, pinned by RewindLogoCurvesTest and site/test/rewind-logo.test.ts.

internal const val CapHeight = 0.74f

private const val RestStep = 0.085f

/**
 * Counts in capital heights, the unit [echoOffset] works in.
 */
internal const val EchoStep = RestStep / CapHeight

internal const val TopSize = 0.3f

/**
 * Lifts the top line's baseline above the top of the big word.
 */
internal const val TopRaise = 0.135f

/**
 * Counts in sizes of the top line.
 */
internal const val GlyphHeight = 0.62f

/**
 * Counts per triangle, in glyph heights.
 */
internal const val GlyphWidth = 0.55f
internal const val GlyphLift = 0.36f

internal const val SmearMillis = 40f
private const val SmearCopies = 6
private const val SmearSpacing = 1.5f
internal const val SmearAlpha = 0.35f

internal const val Echoes = 5

internal const val SplashMillis = 2200f

internal const val Bands = Echoes + 1
private const val BandLag = 55f
private const val BandMillis = 330f

internal const val HandOffMillis = SplashMillis + BandMillis + (Bands - 1) * BandLag

private const val TopFadeMillis = 180f

private const val FrontRiseStart = 100f
private const val FrontRiseEnd = 440f
private const val FrontFrom = 0.38f
private const val FrontFadeEnd = 260f
private const val ShineStart = 300f
private const val ShineEnd = 560f

private const val EchoStart = 360f
private const val EchoLag = 75f
private const val EchoFadeMillis = 140f
private const val EchoRiseMillis = 720f
private const val EchoFrom = 1f
private const val EchoFromStep = 0.1f

private const val GlyphStart = 440f
private const val GlyphSteady = 720f
private const val GlyphFlicker = 60f

private const val Half = 0.5f
private const val QuintPower = 5
private const val CubicPower = 3

private fun span(
  t: Float,
  from: Float,
  to: Float,
): Float = ((t - from) / (to - from)).coerceIn(0f, 1f)

private fun outQuint(x: Float): Float = 1f - (1f - x).pow(QuintPower)

private fun inOutCubic(x: Float): Float = if (x < Half) 4f * x * x * x else 1f - (-2f * x + 2f).pow(CubicPower) / 2f

internal fun topAlpha(t: Float): Float = span(t, 0f, TopFadeMillis)

internal fun glyphOn(t: Float): Boolean =
  t >= GlyphSteady || (t >= GlyphStart && floor(t / GlyphFlicker).toInt() % 2 == 1)

/**
 * Counts in capital heights.
 */
internal fun frontOffset(t: Float): Float = FrontFrom * (1f - outQuint(span(t, FrontRiseStart, FrontRiseEnd)))

internal fun frontAlpha(t: Float): Float = span(t, FrontRiseStart, FrontFadeEnd)

internal fun shine(t: Float): Float = span(t, ShineStart, ShineEnd)

private fun echoStart(index: Int): Float = EchoStart + index * EchoLag

internal fun echoAlpha(
  index: Int,
  t: Float,
): Float = span(t, echoStart(index), echoStart(index) + EchoFadeMillis)

/**
 * Gives the offset in capital heights: echo [index] rises from just over a letter's height below to [step] times its
 * place in the stack.
 */
internal fun echoOffset(
  index: Int,
  t: Float,
  step: Float = EchoStep,
): Float {
  val from = EchoFrom + EchoFromStep * index
  val to = step * (index + 1)
  return from + (to - from) * outQuint(span(t, echoStart(index), echoStart(index) + EchoRiseMillis))
}

/**
 * Takes [distance] in hairlines, the site's CSS pixels.
 */
internal fun smearSamples(distance: Float): Int = min(SmearCopies, 1 + floor(distance / SmearSpacing).toInt())

internal fun bandProgress(
  index: Int,
  t: Float,
): Float {
  val start = SplashMillis + index * BandLag
  return inOutCubic(span(t, start, start + BandMillis))
}
