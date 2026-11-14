package com.pocketvcr.ui.components

import kotlin.math.PI
import kotlin.math.sqrt
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.DurationUnit

/**
 * The geometry of the two tape packs (docs/vcr-spec.md, "The cassette"). The amount of tape is
 * constant, so the packs trade area, and a reel's angle is a function of how much tape has passed:
 * no clock is involved, so the reels turn exactly when the position moves, slowly in play and fast
 * while winding.
 */
internal object TapeReels {
  const val HubRadiusMm = 13f
  const val FullRadiusMm = 43f
  val StandardRuntime: Duration = 120.minutes

  private const val TapeSpeedMmPerSecond = 33.35f
  private const val PackAreaMm = FullRadiusMm * FullRadiusMm - HubRadiusMm * HubRadiusMm

  /** The radius of a pack that holds [share] of the tape, from 0 (the bare hub) to 1. */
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

  /**
   * Every video fills the whole tape, so the tape's thickness follows from the runtime:
   * a pack that grows by one layer has made one turn.
   */
  private fun turnsPerMm(runtime: Duration): Float {
    val tapeLengthMm = TapeSpeedMmPerSecond * runtime.toDouble(DurationUnit.SECONDS).toFloat()
    return tapeLengthMm / (PI.toFloat() * PackAreaMm)
  }
}
