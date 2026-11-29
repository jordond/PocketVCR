// Ports the tape packs and the hubs from the app: TapeReels.kt for the geometry and ReelMotion.kt
// for how the hubs spin up and brake (mobile/core/src/com/pocketvcr/ui/hardware/cassette/).

const HubRadiusMm = 13
const FullRadiusMm = 43
const TapeSpeedMmPerSecond = 33.35
const PackAreaMm = FullRadiusMm * FullRadiusMm - HubRadiusMm * HubRadiusMm

/**
 * Computes the geometry of the two tape packs. The amount of tape is constant, so the packs trade
 * area, and a reel's angle is a function of how much tape has passed. The reels turn exactly when
 * the position moves, slowly in play and fast while winding.
 */
export const TapeReels = {
  HubRadiusMm,
  FullRadiusMm,

  /**
   * Returns the radius of a pack that holds `share` of the tape, from 0 (the bare hub) to 1.
   */
  packRadiusMm: (share: number): number =>
    Math.sqrt(HubRadiusMm * HubRadiusMm + Math.min(1, Math.max(0, share)) * PackAreaMm),

  takeUpRadiusMm: (played: number): number => TapeReels.packRadiusMm(played),

  supplyRadiusMm: (played: number): number => TapeReels.packRadiusMm(1 - Math.min(1, Math.max(0, played))),

  takeUpTurns: (played: number, runtimeSeconds: number): number =>
    (TapeReels.takeUpRadiusMm(played) - HubRadiusMm) * turnsPerMm(runtimeSeconds),

  supplyTurns: (played: number, runtimeSeconds: number): number =>
    (FullRadiusMm - TapeReels.supplyRadiusMm(played)) * turnsPerMm(runtimeSeconds),
}

/**
 * Every video fills the whole tape, so a pack that grows by one layer has made one turn.
 */
const turnsPerMm = (runtimeSeconds: number): number => (TapeSpeedMmPerSecond * runtimeSeconds) / (Math.PI * PackAreaMm)

const RadiansPerTurn = 2 * Math.PI
const SpinUpSeconds = 0.35
const BrakeSeconds = 0.12
const BlurStartRadiansPerSecond = 10
const BlurFullRadiansPerSecond = 24
const RestingTurnsPerSecond = 0.01
const ShortestTickMillis = 16
/**
 * Time without movement after which the position counts as stopped.
 */
const StallMillis = 250

/**
 * Animates the two hubs while the tape moves. The position arrives in ticks (a video's
 * `currentTime`), so the hubs do not follow it directly. Each hub's speed is measured from the last
 * two positions and approached with a time constant, slower to spin up than to brake. The drawn
 * angle is that speed integrated over time. Call `advance` once for each frame drawn.
 */
export class ReelMotion {
  supplyTurns = 0
  takeUpTurns = 0
  resting = true

  private started = false
  private lastMillis = 0
  private lastChangeMillis = 0
  private supplyTarget = 0
  private takeUpTarget = 0
  private supplyMeasured = 0
  private takeUpMeasured = 0
  private supplySpeed = 0
  private takeUpSpeed = 0

  /**
   * Returns how far the hub teeth have smeared into a ring, from 0 to 1, by the
   * speed of the faster hub.
   */
  get blur(): number {
    const fastest = Math.max(Math.abs(this.supplySpeed), Math.abs(this.takeUpSpeed)) * RadiansPerTurn
    const blur = (fastest - BlurStartRadiansPerSecond) / (BlurFullRadiansPerSecond - BlurStartRadiansPerSecond)
    return Math.min(1, Math.max(0, blur))
  }

  /**
   * Moves the hubs on to `nowMillis` with the tape at `played`. Without `eased` the hubs turn exactly as the position does.
   */
  advance(nowMillis: number, played: number, runtimeSeconds: number, eased: boolean): void {
    const supply = TapeReels.supplyTurns(played, runtimeSeconds)
    const takeUp = TapeReels.takeUpTurns(played, runtimeSeconds)
    if (!this.started || !eased) {
      this.started = true
      this.follow(nowMillis, supply, takeUp)
      return
    }
    if (this.resting) this.lastMillis = nowMillis
    const seconds = (nowMillis - this.lastMillis) / 1000
    this.lastMillis = nowMillis

    if (supply !== this.supplyTarget || takeUp !== this.takeUpTarget) {
      const since = this.resting
        ? StallMillis
        : Math.min(StallMillis, Math.max(ShortestTickMillis, nowMillis - this.lastChangeMillis))
      this.supplyMeasured = ((supply - this.supplyTarget) * 1000) / since
      this.takeUpMeasured = ((takeUp - this.takeUpTarget) * 1000) / since
      this.supplyTarget = supply
      this.takeUpTarget = takeUp
      this.lastChangeMillis = nowMillis
    } else if (nowMillis - this.lastChangeMillis > StallMillis) {
      this.supplyMeasured = 0
      this.takeUpMeasured = 0
    }
    // Hitting either end of the tape stops the reels dead.
    if (played <= 0 || played >= 1) {
      this.stop()
      return
    }

    this.supplySpeed = approach(this.supplySpeed, this.supplyMeasured, seconds)
    this.takeUpSpeed = approach(this.takeUpSpeed, this.takeUpMeasured, seconds)
    this.supplyTurns += this.supplySpeed * seconds
    this.takeUpTurns += this.takeUpSpeed * seconds
    this.resting = false
    if (this.supplyMeasured === 0 && this.takeUpMeasured === 0 && slow(this.supplySpeed) && slow(this.takeUpSpeed)) {
      this.stop()
    }
  }

  /**
   * Turns the hubs towards the given speeds, in turns per second, while the position
   * holds at `played`. The site's ident uses this at the head of the tape. The app does
   * not need it. It spins up and brakes as `advance` does, and leaves the hubs where
   * `advance` can carry on from them.
   */
  spin(nowMillis: number, supplyPerSecond: number, takeUpPerSecond: number, played: number, runtimeSeconds: number) {
    this.started = true
    if (this.resting) this.lastMillis = nowMillis
    const seconds = (nowMillis - this.lastMillis) / 1000
    this.lastMillis = nowMillis
    this.supplyTarget = TapeReels.supplyTurns(played, runtimeSeconds)
    this.takeUpTarget = TapeReels.takeUpTurns(played, runtimeSeconds)
    this.lastChangeMillis = nowMillis
    this.supplyMeasured = supplyPerSecond
    this.takeUpMeasured = takeUpPerSecond
    this.supplySpeed = approach(this.supplySpeed, supplyPerSecond, seconds)
    this.takeUpSpeed = approach(this.takeUpSpeed, takeUpPerSecond, seconds)
    this.supplyTurns += this.supplySpeed * seconds
    this.takeUpTurns += this.takeUpSpeed * seconds
    this.resting = false
    if (supplyPerSecond === 0 && takeUpPerSecond === 0 && slow(this.supplySpeed) && slow(this.takeUpSpeed)) this.stop()
  }

  private follow(nowMillis: number, supply: number, takeUp: number): void {
    this.supplyTurns += supply - this.supplyTarget
    this.takeUpTurns += takeUp - this.takeUpTarget
    this.supplyTarget = supply
    this.takeUpTarget = takeUp
    this.lastMillis = nowMillis
    this.lastChangeMillis = nowMillis
    this.stop()
  }

  private stop(): void {
    this.supplyMeasured = 0
    this.takeUpMeasured = 0
    this.supplySpeed = 0
    this.takeUpSpeed = 0
    this.resting = true
  }
}

const slow = (speed: number): boolean => Math.abs(speed) < RestingTurnsPerSecond

function approach(speed: number, target: number, seconds: number): number {
  const constant = Math.abs(target) > Math.abs(speed) ? SpinUpSeconds : BrakeSeconds
  return speed + (target - speed) * Math.min(1, seconds / constant)
}
