package com.pocketvcr.feature.intro.ui.components

import kotlin.math.floor
import kotlin.math.min
import kotlin.math.pow

// The rewind logo's motion, as pure maths over the time since it began, in milliseconds.
// The site's television plays the same logo: site/src/scripts/rewind-logo.ts carries these
// constants under the same names, and RewindLogoCurvesTest.kt and site/test/rewind-logo.test.ts pin
// the same values, so a change on either side shows up on the other.

/** The height of a capital, in sizes of the big word. */
internal const val CapHeight = 0.74f

/** How far below the big word each echo rests, one step per layer, in sizes of the big word. */
internal const val RestStep = 0.085f

/** [RestStep] in capital heights, the unit [echoOffset] works in. */
internal const val EchoStep = RestStep / CapHeight

/** The top line's size, and how far its baseline sits above the top of the big word, in sizes of the big word. */
internal const val TopSize = 0.3f
internal const val TopRaise = 0.135f

/** The rewind glyph's height in sizes of the top line, its width per triangle in its heights, and its centre's lift. */
internal const val GlyphHeight = 0.62f
internal const val GlyphWidth = 0.55f
internal const val GlyphLift = 0.36f

/** How far behind each moving layer the motion blur reaches, and the most copies it draws. */
internal const val SmearMillis = 40f
internal const val SmearCopies = 6
internal const val SmearSpacing = 1.5f
internal const val SmearAlpha = 0.35f

/** The echoes, front to back. */
internal const val Echoes = 5

/** The hand-off begins: the logo has held still since the last echo settled. */
internal const val SplashMillis = 2200f

/** Bands in the sweep: one per echo, then the yellow of card 1's ground. */
internal const val Bands = Echoes + 1
internal const val BandLag = 55f
internal const val BandMillis = 330f

/** The last band has covered the screen, so the splash leaves and card 1 shows. */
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

/** How far [t] is from [from] to [to], from 0 to 1. */
private fun span(
  t: Float,
  from: Float,
  to: Float,
): Float = ((t - from) / (to - from)).coerceIn(0f, 1f)

private fun outQuint(x: Float): Float = 1f - (1f - x).pow(QuintPower)

private fun inOutCubic(x: Float): Float = if (x < Half) 4f * x * x * x else 1f - (-2f * x + 2f).pow(CubicPower) / 2f

/** The top line, outline only, fading in. */
internal fun topAlpha(t: Float): Float = span(t, 0f, TopFadeMillis)

/** The rewind glyph flickers on, in steps of [GlyphFlicker], then stays on. */
internal fun glyphOn(t: Float): Boolean =
  t >= GlyphSteady || (t >= GlyphStart && floor(t / GlyphFlicker).toInt() % 2 == 1)

/** How far below its place the front of the big word is, in capital heights. */
internal fun frontOffset(t: Float): Float = FrontFrom * (1f - outQuint(span(t, FrontRiseStart, FrontRiseEnd)))

internal fun frontAlpha(t: Float): Float = span(t, FrontRiseStart, FrontFadeEnd)

/** How far the front's gradient has faded in over its flat gold. */
internal fun shine(t: Float): Float = span(t, ShineStart, ShineEnd)

private fun echoStart(index: Int): Float = EchoStart + index * EchoLag

internal fun echoAlpha(
  index: Int,
  t: Float,
): Float = span(t, echoStart(index), echoStart(index) + EchoFadeMillis)

/**
 * How far below the big word echo [index] is, in capital heights: it rises from just over a
 * letter's height below to [step] times its place in the stack.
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

/** How many copies the motion blur draws along a path [distance] long, in hairlines (the site's CSS pixels). */
internal fun smearSamples(distance: Float): Int = min(SmearCopies, 1 + floor(distance / SmearSpacing).toInt())

/** How far band [index] of the hand-off has risen, from 0 at the bottom to 1 past the top. */
internal fun bandProgress(
  index: Int,
  t: Float,
): Float {
  val start = SplashMillis + index * BandLag
  return inOutCubic(span(t, start, start + BandMillis))
}
