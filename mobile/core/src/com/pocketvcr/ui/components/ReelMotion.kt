package com.pocketvcr.ui.components

import kotlin.math.PI
import kotlin.math.abs
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

private const val MillisPerSecond = 1000f
private const val RadiansPerTurn = 2f * PI.toFloat()
private const val SpinUpSeconds = 0.35f
private const val BrakeSeconds = 0.12f
private const val BlurStartRadiansPerSecond = 10f
private const val BlurFullRadiansPerSecond = 24f
private const val RestingTurnsPerSecond = 0.01f
private const val ShortestTickMillis = 16L

/**
 * How the two hubs are drawn while the tape moves. The tape position arrives in ticks, so
 * the hubs do not follow it directly: each hub's speed is measured from the last two positions and
 * approached with a time constant, slower to spin up than to brake, and the drawn angle is that
 * speed added up. The angle is decoration and may drift from the position; the packs do not.
 *
 * Call [advance] once for each frame drawn. While it is [resting] a frame need not be drawn until
 * the position moves.
 */
internal class ReelMotion {
  var supplyTurns = 0f
    private set
  var takeUpTurns = 0f
    private set

  /** How far the hub teeth have smeared into a ring, from 0 to 1, by the speed of the faster hub. */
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

  /** Whether [played] is somewhere other than where the last frame left the tape. */
  fun moved(
    played: Float,
    runtime: Duration,
  ): Boolean = !started || TapeReels.takeUpTurns(played, runtime) != takeUpTarget

  /**
   * Moves the hubs on to [nowMillis] with the tape at [played]. Without [eased], which is for a
   * clock that does not run, the hubs turn exactly as the position does.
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
    /** The position is taken to have stopped when it has not moved for this long. */
    const val StallMillis = 250L

    /** How long frames are asked for after the position last moved, so a brake is drawn to its end. */
    const val SettleMillis = 900L
  }
}
