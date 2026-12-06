package com.pocketvcr.ui.takeover

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.lerp
import com.pocketvcr.core.model.tape.TapeCase
import com.pocketvcr.designsystem.theme.Motion
import com.pocketvcr.ui.hardware.WellCover
import com.pocketvcr.ui.sequence.SpringCurve
import com.pocketvcr.ui.sequence.easeBoth
import com.pocketvcr.ui.sequence.easeIn
import com.pocketvcr.ui.sequence.easeOut
import com.pocketvcr.ui.sequence.mix
import com.pocketvcr.ui.sequence.segment
import kotlin.math.PI
import kotlin.math.sin

private const val SeatingFade = 0.12f
private const val DeckEntranceEnd = 0.3f

// Until here the tape is pulled out of its sleeve, when it has one. Otherwise the cassette waits.
private const val GlideStart = 0.1f
private const val SleeveDropEnd = 0.3f
private const val GlideEnd = 0.6f
private const val DropEnd = 0.78f
private const val SettleEnd = 0.9f
private const val SettleDip = 0.015f
private const val HoverScale = 0.9f / 0.802f

// The members' case plays the board's pull-out over the time the sleeve's runs to the end of the glide: the lid
// swings open, the tape lifts off its posts, and the glide that turns it flat runs from there. The case drops away
// as the tape leaves it.
private const val CaseLidEnd = 0.3f * GlideEnd
private const val CaseLiftStart = 0.28f * GlideEnd
private const val CaseLiftEnd = 0.55f * GlideEnd
private const val CaseDropStart = 0.62f * GlideEnd
private const val CaseDropEnd = 0.9f * GlideEnd
private const val CaseLiftScale = 1.08f

// A share of the case's height.
private const val CaseLiftRise = 36f / 272f

/**
 * Turns the members' case's lid this far open, in degrees, which lays it nearly flat beside the tray.
 */
internal const val CaseLidOpen = 170f

// Shares of the cassette's place: a flap's waits below by height, a shutter's to the left by width. A side load's
// waits flat, at its seated size, just past the deck's left edge, and slides the whole way in.
private const val FlapBelow = 0.9f
private const val ShutterAside = 0.4f

// A share of the scale the cassette lies at.
private const val DoorFrom = 0.6f
private const val EngageEnd = 0.95f

// At SettleEnd, so the lid never shuts under a cassette still drawn over it.
private const val LidStart = 0.9f
private const val TapeInStart = 0.8f
private const val ReducedSeatingFade = 0.5f
private const val ReducedFadeOutStart = 0.5f
private const val ReducedCassetteFadeIn = 0.2f
private const val ReducedLidStart = 0.6f

// Threading runs at half speed until the loading bar starts: the first 45 percent of its motion takes 1350 ms and the
// rest 825 ms. The speed rises over ThreadingBlend of the step's time after that, so nothing moving then jerks.
private const val ThreadingSlowTime = 1350f / 2175f
private const val ThreadingSlowMotion = 0.45f
private const val ThreadingBlend = 0.12f
private const val ThreadingFade = 0.15f
private const val TelevisionDropEnd = 0.4f
private const val LoadingBarStart = 0.45f
private const val LoadingBarEnd = 0.95f
private const val ThreadStart = 0.1f
private const val ThreadEnd = 0.9f
private const val ChromeStart = 0.7f

private const val WindTurns = 1.5f
private const val EngageTurns = 18f / 360f
private const val ThreadTurns = 90f / 360f

@Immutable
internal data class CassetteFrame(
  val pose: CassettePose,
  val alpha: Float,
  /**
   * Runs from 0, lying on what is under it, up to 1.
   */
  val lift: Float,
  /**
   * Means the deck draws the cassette under its lid.
   */
  val seated: Boolean,
)

@Immutable
internal data class SleeveFrame(
  val offsetY: Float,
  /**
   * Means part of the cassette is still in the sleeve, which is drawn over it.
   */
  val covers: Boolean,
)

@Immutable
internal data class CaseFrame(
  /**
   * Runs from 0, shut, to [CaseLidOpen].
   */
  val lidAngle: Float,
  val offsetY: Float,
  /**
   * Means the tape still sits on the tray's posts, and the lid is drawn over it.
   */
  val covers: Boolean,
)

@Immutable
internal data class DeckFrame(
  val offsetY: Float,
  val alpha: Float,
  val lid: Float,
)

/**
 * Feeds both the takeover's deck and the player's, so the two agree where one hands over to the other. Unthreading and
 * Unseating are Threading and Seating played backwards.
 */
internal object TakeoverMechanism {
  fun lid(
    stage: TakeoverStage,
    progress: Float,
  ): Float =
    when (stage.forward) {
      TakeoverStage.Seating -> Motion.EaseOut.transform(segment(stage.forwardProgress(progress), LidStart, 1f))
      else -> 1f
    }

  fun windingTurns(wound: Float): Float = -WindTurns * wound.coerceIn(0f, 1f)

  fun supplyTurns(
    stage: TakeoverStage,
    progress: Float,
  ): Float = engaged(stage, progress) * EngageTurns - threaded(stage, progress) * ThreadTurns

  fun takeUpTurns(
    stage: TakeoverStage,
    progress: Float,
  ): Float = engaged(stage, progress) * EngageTurns + threaded(stage, progress) * ThreadTurns

  val SupplyTurnsLoaded: Float = EngageTurns - ThreadTurns

  val TakeUpTurnsLoaded: Float = EngageTurns + ThreadTurns

  /**
   * Gives a share of the distance that hides it: 1 out of sight, 0 in place, a little below 0 as it overshoots.
   */
  fun televisionRaise(
    stage: TakeoverStage,
    progress: Float,
    reducedMotion: Boolean,
  ): Float =
    when {
      reducedMotion -> {
        0f
      }
      stage.forward == TakeoverStage.Threading -> {
        1f - TelevisionPop.at(segment(stage.forwardProgress(progress), 0f, TelevisionDropEnd))
      }
      else -> {
        1f
      }
    }

  fun televisionOn(
    stage: TakeoverStage,
    progress: Float,
  ): Boolean = stage.forward == TakeoverStage.Threading && stage.forwardProgress(progress) >= TelevisionDropEnd

  fun loadingBar(
    stage: TakeoverStage,
    progress: Float,
  ): Float? {
    if (stage != TakeoverStage.Threading) return null
    val q = stage.forwardProgress(progress)
    return if (q >= LoadingBarStart) segment(q, LoadingBarStart, LoadingBarEnd) else null
  }

  fun chromeAlpha(
    stage: TakeoverStage,
    progress: Float,
    reducedMotion: Boolean,
  ): Float =
    when {
      stage.forward != TakeoverStage.Threading -> 0f
      reducedMotion -> 1f
      else -> segment(stage.forwardProgress(progress), ChromeStart, 1f)
    }

  fun tapeIn(
    stage: TakeoverStage,
    progress: Float,
  ): Boolean =
    when (stage.forward) {
      TakeoverStage.Seating -> stage.forwardProgress(progress) >= TapeInStart
      else -> true
    }

  private val TelevisionPop =
    SpringCurve(
      Motion.Pop,
      TakeoverStage.Threading.length.inWholeMilliseconds * ThreadingSlowTime * TelevisionDropEnd / ThreadingSlowMotion,
    )

  private fun engaged(
    stage: TakeoverStage,
    progress: Float,
  ): Float =
    when (stage.forward) {
      TakeoverStage.Seating -> Motion.EaseOut.transform(segment(stage.forwardProgress(progress), DropEnd, EngageEnd))
      else -> 1f
    }

  private fun threaded(
    stage: TakeoverStage,
    progress: Float,
  ): Float =
    if (stage.forward == TakeoverStage.Threading) {
      easeBoth(segment(stage.forwardProgress(progress), ThreadStart, ThreadEnd))
    } else {
      0f
    }
}

/**
 * Plays Unthreading and Unseating as Threading and Seating backwards, so the poses at the joins match by construction.
 * Progress outside 0..1 is clamped. With [reducedMotion] nothing travels or springs: the grounds cross-fade, and the
 * cassette and deck stay where they rest.
 */
internal class TakeoverChoreography(
  val geometry: TakeoverGeometry,
  val reducedMotion: Boolean,
  private val cover: WellCover = WellCover.Lid,
  // In pixels, while the lid is open.
  private val carriageRise: Float = 0f,
) {
  /**
   * Gives the flood in the sleeve's colour, which clears to the player's ground in Threading.
   */
  fun washAlpha(
    stage: TakeoverStage,
    progress: Float,
  ): Float {
    val q = stage.forwardProgress(progress)
    return when (stage.forward) {
      TakeoverStage.Seating -> segment(q, 0f, if (reducedMotion) ReducedSeatingFade else SeatingFade)
      else -> 1f - segment(q, 0f, if (reducedMotion) 1f else ThreadingFade)
    }
  }

  fun deck(
    stage: TakeoverStage,
    progress: Float,
  ): DeckFrame {
    val q = stage.forwardProgress(progress)
    return when (stage.forward) {
      TakeoverStage.Seating -> {
        val entrance = Motion.EaseOut.transform(segment(q, 0f, DeckEntranceEnd))
        DeckFrame(
          offsetY = if (reducedMotion) 0f else (1f - entrance) * (geometry.container.height - geometry.deck.top),
          alpha = if (reducedMotion) entrance else 1f,
          lid = if (reducedMotion) segment(q, ReducedLidStart, 1f) else TakeoverMechanism.lid(stage, progress),
        )
      }
      else -> {
        DeckFrame(offsetY = 0f, alpha = 1f, lid = 1f)
      }
    }
  }

  fun cassette(
    stage: TakeoverStage,
    progress: Float,
  ): CassetteFrame {
    val q = stage.forwardProgress(progress)
    return when (stage.forward) {
      TakeoverStage.Seating -> seatingCassette(q)
      else -> CassetteFrame(geometry.seatedPose(), alpha = 1f, lift = 0f, seated = true)
    }
  }

  /**
   * Gives null where no sleeve is drawn: everywhere but the start of Seating, and always with [reducedMotion] or no
   * origin, or for a tape in the members' case.
   */
  fun sleeve(
    stage: TakeoverStage,
    progress: Float,
  ): SleeveFrame? {
    val origin = geometry.sleeve?.takeIf { it.case == TapeCase.Sleeve } ?: return null
    if (reducedMotion || stage.forward != TakeoverStage.Seating) return null
    val q = stage.forwardProgress(progress)
    if (q >= SleeveDropEnd) return null
    val drop = Motion.EaseIn.transform(segment(q, GlideStart, SleeveDropEnd))
    val fall = (geometry.container.height - origin.sleeve.top).coerceAtLeast(0f)
    return SleeveFrame(offsetY = drop * fall, covers = q < GlideStart)
  }

  /**
   * Gives null where no case is drawn: everywhere but the start of Seating, and always with [reducedMotion], no
   * origin, or a tape in a sleeve.
   */
  fun case(
    stage: TakeoverStage,
    progress: Float,
  ): CaseFrame? {
    val origin = geometry.sleeve?.takeIf { it.case == TapeCase.Clamshell } ?: return null
    if (reducedMotion || stage.forward != TakeoverStage.Seating) return null
    val q = stage.forwardProgress(progress)
    if (q >= CaseDropEnd) return null
    val drop = Motion.EaseIn.transform(segment(q, CaseDropStart, CaseDropEnd))
    val fall = (geometry.container.height - origin.sleeve.top).coerceAtLeast(0f)
    return CaseFrame(
      lidAngle = CaseLidOpen * easeOut(segment(q, 0f, CaseLidEnd)),
      offsetY = drop * fall,
      covers = q < CaseLiftStart,
    )
  }

  // A carriage lies carriageRise above the well, and the deck brings it down as the lid shuts.
  private fun landedPose(): CassettePose {
    val seated = geometry.seatedPose()
    return if (cover == WellCover.Carriage) seated.copy(center = seated.center - Offset(0f, carriageRise)) else seated
  }

  // The travel may pass 1 and come back.
  private fun wayIn(
    q: Float,
    landed: CassettePose,
  ): WayIn {
    val time = segment(q, GlideEnd, DropEnd)
    val over = landed.copy(scale = landed.scale * HoverScale)
    return when (cover) {
      WellCover.Lid, WellCover.Carriage -> {
        WayIn(over, easeIn(time), dips = true)
      }
      WellCover.Flap -> {
        WayIn(
          over.copy(center = over.center + Offset(0f, geometry.place.height * FlapBelow)),
          easeBoth(time),
          dips = true,
        )
      }
      WellCover.Door -> {
        WayIn(landed.copy(scale = landed.scale * DoorFrom), DoorPop.at(time), dips = false)
      }
      WellCover.Shutter -> {
        WayIn(
          over.copy(center = over.center - Offset(geometry.place.width * ShutterAside, 0f)),
          ShutterSlide.at(time),
          dips = false,
        )
      }
      WellCover.Side -> {
        WayIn(
          landed.copy(center = Offset(geometry.deck.left - geometry.place.width / 2f, landed.center.y)),
          ShutterSlide.at(time),
          dips = false,
        )
      }
    }
  }

  private fun seatingCassette(q: Float): CassetteFrame {
    if (reducedMotion) {
      val alpha = minOf(segment(q, 0f, ReducedCassetteFadeIn), 1f - segment(q, ReducedFadeOutStart, 1f))
      return CassetteFrame(geometry.restPose(), alpha, lift = 1f, seated = false)
    }
    val landed = landedPose()
    val way = wayIn(q, landed)
    val out = if (geometry.sleeve?.case == TapeCase.Clamshell) liftedOff(q) else pulledOut(q)
    val glide = Motion.EaseOut.transform(segment(q, out.glideStart, GlideEnd))
    val settle = if (way.dips) sin(PI.toFloat() * segment(q, DropEnd, SettleEnd)) else 0f
    val waiting = lerp(out.held.center, way.from.center, glide)
    return CassetteFrame(
      pose =
        CassettePose(
          center = lerp(waiting, landed.center, way.travel),
          scale =
            mix(mix(out.held.scale, way.from.scale, glide), landed.scale, way.travel) -
              landed.scale * SettleDip * settle,
          rotation = mix(out.held.rotation, 0f, glide),
        ),
      alpha = 1f,
      lift = out.lift * (1f - way.travel.coerceIn(0f, 1f)),
      seated = q >= SettleEnd,
    )
  }

  // Slides the cassette out of the sleeve's open end, or waits below the screen with no sleeve.
  private fun pulledOut(q: Float): HeldOut {
    val start = geometry.shelfPose()
    val pull = Motion.EaseOut.transform(segment(q, 0f, GlideStart))
    return HeldOut(
      held = start.copy(center = start.center + geometry.pullOut * pull),
      lift = if (geometry.sleeve != null) pull else 1f,
      glideStart = GlideStart,
    )
  }

  // Lifts the tape off the open tray's posts, a little larger as it comes up.
  private fun liftedOff(q: Float): HeldOut {
    val start = geometry.shelfPose()
    val up = Motion.EaseOut.transform(segment(q, CaseLiftStart, CaseLiftEnd))
    val rise = (geometry.sleeve?.sleeve?.height ?: 0f) * CaseLiftRise
    return HeldOut(
      held =
        start.copy(
          center = start.center - Offset(0f, rise * up),
          scale = start.scale * mix(1f, CaseLiftScale, up),
        ),
      lift = up,
      glideStart = CaseLiftEnd,
    )
  }

  private class HeldOut(
    val held: CassettePose,
    val lift: Float,
    val glideStart: Float,
  )

  private class WayIn(
    val from: CassettePose,
    val travel: Float,
    val dips: Boolean,
  )

  private companion object {
    val WayInMillis = TakeoverStage.Seating.length.inWholeMilliseconds * (DropEnd - GlideEnd)
    val DoorPop = SpringCurve(Motion.Pop, WayInMillis)
    val ShutterSlide = SpringCurve(Motion.Clunk, WayInMillis)
  }
}

// Counts in the direction the insert runs, so an eject step reads the same curves backwards.
private fun TakeoverStage.forwardProgress(progress: Float): Float {
  val clamped = progress.coerceIn(0f, 1f)
  val time = if (reversed) 1f - clamped else clamped
  return if (forward == TakeoverStage.Threading) threadingMotion(time) else time
}

private fun threadingMotion(time: Float): Float {
  val slow = ThreadingSlowMotion / ThreadingSlowTime
  // Speed after the blend that brings the motion to 1 by the end of the step.
  val fast = (1f - ThreadingSlowMotion - slow * ThreadingBlend / 2f) / (1f - ThreadingSlowTime - ThreadingBlend / 2f)
  val blendEnd = ThreadingSlowTime + ThreadingBlend
  return when {
    time <= ThreadingSlowTime -> {
      time * slow
    }
    time >= blendEnd -> {
      1f - (1f - time) * fast
    }
    else -> {
      val into = time - ThreadingSlowTime
      ThreadingSlowMotion + into * slow + (fast - slow) * into * into / (2f * ThreadingBlend)
    }
  }
}
