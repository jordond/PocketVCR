package com.pocketvcr.ui.hardware.cassette

import kotlin.math.PI
import kotlin.math.abs
import kotlin.time.Duration

private const val MillisPerSecond = 1000f
private const val RadiansPerTurn = 2f * PI.toFloat()
private const val SpinUpSeconds = 0.35f
private const val BrakeSeconds = 0.12f
private const val BlurStartRadiansPerSecond = 10f
private const val BlurFullRadiansPerSecond = 24f
private const val RestingTurnsPerSecond = 0.01f
private const val ShortestTickMillis = 16L

/**
 * Turns the hubs at a speed measured from the last two positions, which arrive in ticks, approached slower in spin-up
 * than in a brake. The angle is decoration and may drift from the position, and the packs do not. Call [advance] once
 * per frame drawn. While [resting], no frame is needed until the position moves.
 */
internal class ReelMotion {
  var supplyTurns = 0f
    private set
  var takeUpTurns = 0f
    private set

  val blur: Float
    get() {
      val fastest = maxOf(abs(supplySpeed), abs(takeUpSpeed)) * RadiansPerTurn
      return ((fastest - BlurStartRadiansPerSecond) / (BlurFullRadiansPerSecond - BlurStartRadiansPerSecond))
        .coerceIn(0f, 1f)
    }

  var resting = true
    private set

  private var started = false
  private var lastMillis = 0L
  private var lastChangeMillis = 0L
  private var supplyTarget = 0f
  private var takeUpTarget = 0f
  private var supplyMeasured = 0f
  private var takeUpMeasured = 0f
  private var supplySpeed = 0f
  private var takeUpSpeed = 0f

  fun moved(
    played: Float,
    runtime: Duration,
  ): Boolean = !started || TapeReels.takeUpTurns(played, runtime) != takeUpTarget

  /**
   * Moves the hubs on to [nowMillis] with the tape at [played]. Without [eased], for a clock that does not run, the
   * hubs turn exactly as the position does.
   */
  fun advance(
    nowMillis: Long,
    played: Float,
    runtime: Duration,
    eased: Boolean,
  ) {
    val supply = TapeReels.supplyTurns(played, runtime)
    val takeUp = TapeReels.takeUpTurns(played, runtime)
    if (!started || !eased) {
      started = true
      follow(nowMillis, supply, takeUp)
      return
    }
    if (resting) lastMillis = nowMillis
    val seconds = (nowMillis - lastMillis) / MillisPerSecond
    lastMillis = nowMillis

    if (supply != supplyTarget || takeUp != takeUpTarget) {
      val since =
        if (resting) StallMillis else (nowMillis - lastChangeMillis).coerceIn(ShortestTickMillis, StallMillis)
      supplyMeasured = (supply - supplyTarget) * MillisPerSecond / since
      takeUpMeasured = (takeUp - takeUpTarget) * MillisPerSecond / since
      supplyTarget = supply
      takeUpTarget = takeUp
      lastChangeMillis = nowMillis
    } else if (nowMillis - lastChangeMillis > StallMillis) {
      supplyMeasured = 0f
      takeUpMeasured = 0f
    }
    // Hitting either end of the tape stops the reels dead.
    if (played <= 0f || played >= 1f) {
      stop()
      return
    }

    supplySpeed = approach(supplySpeed, supplyMeasured, seconds)
    takeUpSpeed = approach(takeUpSpeed, takeUpMeasured, seconds)
    supplyTurns += supplySpeed * seconds
    takeUpTurns += takeUpSpeed * seconds
    resting = false
    if (supplyMeasured == 0f && takeUpMeasured == 0f && slow(supplySpeed) && slow(takeUpSpeed)) stop()
  }

  private fun follow(
    nowMillis: Long,
    supply: Float,
    takeUp: Float,
  ) {
    supplyTurns += supply - supplyTarget
    takeUpTurns += takeUp - takeUpTarget
    supplyTarget = supply
    takeUpTarget = takeUp
    lastMillis = nowMillis
    lastChangeMillis = nowMillis
    stop()
  }

  private fun stop() {
    supplyMeasured = 0f
    takeUpMeasured = 0f
    supplySpeed = 0f
    takeUpSpeed = 0f
    resting = true
  }

  private fun slow(speed: Float): Boolean = abs(speed) < RestingTurnsPerSecond

  private fun approach(
    speed: Float,
    target: Float,
    seconds: Float,
  ): Float {
    val constant = if (abs(target) > abs(speed)) SpinUpSeconds else BrakeSeconds
    return speed + (target - speed) * (seconds / constant).coerceAtMost(1f)
  }

  companion object {
    const val StallMillis = 250L

    /**
     * Keeps frames coming this long after the position last moved, so a brake is drawn to its end.
     */
    const val SettleMillis = 900L
  }
}
