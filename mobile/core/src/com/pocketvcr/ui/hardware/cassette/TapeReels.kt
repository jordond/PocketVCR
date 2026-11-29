package com.pocketvcr.ui.hardware.cassette

import kotlin.math.PI
import kotlin.math.sqrt
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.DurationUnit

/**
 * Turns the reels by how much tape has passed, with no clock, so they turn exactly when the position moves
 * (docs/specs/vcr.md, "The cassette").
 */
internal object TapeReels {
  const val HubRadiusMm = 13f
  const val FullRadiusMm = 43f
  val StandardRuntime: Duration = 120.minutes

  private const val TapeSpeedMmPerSecond = 33.35f
  private const val PackAreaMm = FullRadiusMm * FullRadiusMm - HubRadiusMm * HubRadiusMm

  /**
   * Gives the radius of a pack that holds [share] of the tape: 0 is the bare hub, and 1 the full pack.
   */
  fun packRadiusMm(share: Float): Float = sqrt(HubRadiusMm * HubRadiusMm + share.coerceIn(0f, 1f) * PackAreaMm)

  fun takeUpRadiusMm(played: Float): Float = packRadiusMm(played)

  fun supplyRadiusMm(played: Float): Float = packRadiusMm(1f - played.coerceIn(0f, 1f))

  fun takeUpTurns(
    played: Float,
    runtime: Duration,
  ): Float = (takeUpRadiusMm(played) - HubRadiusMm) * turnsPerMm(runtime)

  fun supplyTurns(
    played: Float,
    runtime: Duration,
  ): Float = (FullRadiusMm - supplyRadiusMm(played)) * turnsPerMm(runtime)

  // Every video fills the whole tape, so the tape's thickness follows from the runtime: one layer is one turn.
  private fun turnsPerMm(runtime: Duration): Float {
    val tapeLengthMm = TapeSpeedMmPerSecond * runtime.toDouble(DurationUnit.SECONDS).toFloat()
    return tapeLengthMm / (PI.toFloat() * PackAreaMm)
  }
}
