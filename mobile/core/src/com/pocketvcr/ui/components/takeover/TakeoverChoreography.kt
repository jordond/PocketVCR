package com.pocketvcr.ui.components.takeover

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import com.pocketvcr.ui.components.CassetteFaceLabel
import com.pocketvcr.ui.theme.Motion
import kotlin.math.PI
import kotlin.math.sin

private val ConvertingMillis =
  TakeoverStage.Converting.length.inWholeMilliseconds
    .toFloat()
private const val ArrivalScale = 0.6f
private const val ShellPopEnd = 0.39f
private const val HeadlineStart = 0.11f
private const val HeadlineEnd = 0.33f
private const val PictureShrinkStart = 0.11f
private const val PictureShrinkEnd = 0.56f
private const val PictureFadeStart = 0.5f
private const val PictureFadeEnd = 0.83f
private const val WindStart = 0.33f
private const val WindEnd = 0.94f
private const val WindTurns = 1.5f
private const val NameStart = 0.56f
private const val NameEnd = 0.89f
private const val StarPop = 0.22f
private const val PictureWidthFraction = 0.77f
private const val PictureAspect = 0.75f
private const val ReducedPictureFadeIn = 0.25f
private const val ReducedPictureFadeOut = 0.7f

private const val SeatingFade = 0.12f
private const val DeckEntranceEnd = 0.3f

/** Until here the tape is pulled out of its sleeve, when it has one. Otherwise the cassette waits. */
private const val GlideStart = 0.1f
private const val SleeveDropEnd = 0.3f
private const val GlideEnd = 0.6f
private const val DropEnd = 0.78f
private const val SettleEnd = 0.9f
private const val SettleDip = 0.015f
private const val HoverScale = 0.9f / 0.802f
private const val EngageEnd = 0.95f

/** The lid starts to shut once the cassette lies in the well ([SettleEnd]), so it never shuts under a cassette still drawn over it. */
private const val LidStart = 0.9f
private const val TapeInStart = 0.8f
private const val StarShrinkEnd = 0.1f
private const val ReducedSeatingFade = 0.5f
private const val ReducedFadeOutStart = 0.5f
private const val ReducedCassetteFadeIn = 0.2f
private const val ReducedLidStart = 0.6f

/**
 * Step 3 is drawn at half speed until the loading bar starts: the first 45 percent of its motion
 * takes 1350 ms and the rest 825 ms. The speed rises over the [ThreadingBlend] of the step's
 * time that follows that point, so what is moving then does not jerk.
 */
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

private const val EngageTurns = 18f / 360f
private const val ThreadTurns = 90f / 360f

private val StarStarts = floatArrayOf(0.61f, 0.78f)

internal const val StarCount = 2

/** Where the cassette of the overlay is, how much of its shadow shows, and whether the deck has it. */
@Immutable
internal data class CassetteFrame(
  val pose: CassettePose,
  val alpha: Float,
  /** How far the cassette is above what is under it, from 0 (lying on it) to 1. */
  val lift: Float,
  /** The cassette lies in the well, where the deck draws it under its lid. */
  val seated: Boolean,
)

/** The copy of the sleeve that the tape is pulled out of. */
@Immutable
internal data class SleeveFrame(
  /** How far below its place on the shelf the sleeve has dropped, in pixels. */
  val offsetY: Float,
  /** Part of the cassette is still in the sleeve, which is drawn over it. */
  val covers: Boolean,
)

@Immutable
internal data class DeckFrame(
  val offsetY: Float,
  val alpha: Float,
  val lid: Float,
)

@Immutable
internal data class PictureFrame(
  val rect: Rect,
  val alpha: Float,
)

/**
 * What the deck's mechanism does through the insert and the eject, as pure functions of the step
 * and its progress. The takeover's own deck and the player's deck both draw from these, so
 * the two agree where one hands over to the other. Unthreading and Unseating are Threading and
 * Seating played backwards.
 */
internal object Mechanism {
  /** How far the lid has swung shut, from 0 to 1. */
  fun lid(
    stage: TakeoverStage,
    progress: Float,
  ): Float =
    when (stage.forward) {
      TakeoverStage.Converting -> 0f
      TakeoverStage.Seating -> Motion.EaseOut.transform(segment(stage.forwardProgress(progress), LidStart, 1f))
      else -> 1f
    }

  /** The turns the spindles add to the supply hub as they engage it and as the tape is threaded. */
  fun supplyTurns(
    stage: TakeoverStage,
    progress: Float,
  ): Float = engaged(stage, progress) * EngageTurns - threaded(stage, progress) * ThreadTurns

  /** The turns the spindles add to the take-up hub, which threading turns the other way. */
  fun takeUpTurns(
    stage: TakeoverStage,
    progress: Float,
  ): Float = engaged(stage, progress) * EngageTurns + threaded(stage, progress) * ThreadTurns

  /** The turns a loaded deck at rest has added to the supply hub. */
  val SupplyTurnsLoaded: Float = EngageTurns - ThreadTurns

  /** The turns a loaded deck at rest has added to the take-up hub. */
  val TakeUpTurnsLoaded: Float = EngageTurns + ThreadTurns

  /**
   * How far above its place the television is, in shares of the distance that hides it: 1 while it
   * is out of sight, 0 in place, and a little below 0 as it overshoots.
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

  /** The tube is switched on once the television has landed. */
  fun televisionOn(
    stage: TakeoverStage,
    progress: Float,
  ): Boolean = stage.forward == TakeoverStage.Threading && stage.forwardProgress(progress) >= TelevisionDropEnd

  /** How full the loading bar on the screen is, from 0 to 1, or null where there is none. */
  fun loadingBar(
    stage: TakeoverStage,
    progress: Float,
  ): Float? {
    if (stage != TakeoverStage.Threading) return null
    val q = stage.forwardProgress(progress)
    return if (q >= LoadingBarStart) segment(q, LoadingBarStart, LoadingBarEnd) else null
  }

  /** How far the title and the buttons around the television and the deck have faded in. */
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

  /** Whether the deck's display has found the tape. */
  fun tapeIn(
    stage: TakeoverStage,
    progress: Float,
  ): Boolean =
    when (stage.forward) {
      TakeoverStage.Converting -> false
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
      TakeoverStage.Converting -> 0f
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
 * All the timing and geometry of the takeover as pure functions of the step and its progress
 *. Unthreading and Unseating are Threading and Seating played backwards, so they share every
 * curve and the poses at the joins match by construction. Progress outside 0..1 is clamped.
 *
 * With [reducedMotion] nothing travels or springs: the grounds cross-fade, and the cassette and
 * deck stay where they rest.
 */
internal class TakeoverChoreography(
  val geometry: TakeoverGeometry,
  val reducedMotion: Boolean,
) {
  private val pop = SpringCurve(Motion.Pop, ConvertingMillis * ShellPopEnd)
  private val starPop = SpringCurve(Motion.Pop, ConvertingMillis * StarPop)

  fun yellowAlpha(stage: TakeoverStage): Float =
    if (geometry.afterConversion && (stage == TakeoverStage.Converting || stage == TakeoverStage.Seating)) 1f else 0f

  /** How much the magenta ground of step 2 covers. In step 3 it clears to the player's own ground. */
  fun magentaAlpha(
    stage: TakeoverStage,
    progress: Float,
  ): Float {
    val q = stage.forwardProgress(progress)
    return when (stage.forward) {
      TakeoverStage.Converting -> 0f
      TakeoverStage.Seating -> segment(q, 0f, if (reducedMotion) ReducedSeatingFade else SeatingFade)
      else -> 1f - segment(q, 0f, if (reducedMotion) 1f else ThreadingFade)
    }
  }

  fun headlineAlpha(
    stage: TakeoverStage,
    progress: Float,
  ): Float {
    if (!geometry.afterConversion) return 0f
    val q = progress.coerceIn(0f, 1f)
    return when (stage) {
      TakeoverStage.Converting -> segment(q, HeadlineStart, HeadlineEnd)
      TakeoverStage.Seating -> 1f - segment(q, 0f, StarShrinkEnd)
      else -> 0f
    }
  }

  fun deck(
    stage: TakeoverStage,
    progress: Float,
  ): DeckFrame {
    val q = stage.forwardProgress(progress)
    return when (stage.forward) {
      TakeoverStage.Converting -> {
        DeckFrame(offsetY = 0f, alpha = 0f, lid = 0f)
      }
      TakeoverStage.Seating -> {
        val entrance = Motion.EaseOut.transform(segment(q, 0f, DeckEntranceEnd))
        DeckFrame(
          offsetY = if (reducedMotion) 0f else (1f - entrance) * (geometry.container.height - geometry.deck.top),
          alpha = if (reducedMotion) entrance else 1f,
          lid = if (reducedMotion) segment(q, ReducedLidStart, 1f) else Mechanism.lid(stage, progress),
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
      TakeoverStage.Converting -> convertingCassette(q)
      TakeoverStage.Seating -> seatingCassette(q)
      else -> CassetteFrame(geometry.seatedPose(), alpha = 1f, lift = 0f, seated = true)
    }
  }

  /**
   * The sleeve a tape from the shelf is pulled out of: it stays where the shelf had it while
   * the tape slides out, then drops off the bottom of the screen. Null where no sleeve is drawn,
   * which is everywhere but that part of Seating, and always with [reducedMotion] or no origin.
   */
  fun sleeve(
    stage: TakeoverStage,
    progress: Float,
  ): SleeveFrame? {
    val origin = geometry.sleeve ?: return null
    if (reducedMotion || stage.forward != TakeoverStage.Seating) return null
    val q = stage.forwardProgress(progress)
    if (q >= SleeveDropEnd) return null
    val drop = Motion.EaseIn.transform(segment(q, GlideStart, SleeveDropEnd))
    val fall = (geometry.container.height - origin.sleeve.top).coerceAtLeast(0f)
    return SleeveFrame(offsetY = drop * fall, covers = q < GlideStart)
  }

  /** How much of the tape has been wound into the cassette that step 1 is making, from 0 to 1. */
  fun wound(
    stage: TakeoverStage,
    progress: Float,
  ): Float =
    when {
      stage != TakeoverStage.Converting -> 1f
      reducedMotion -> 1f
      else -> Motion.EaseOut.transform(segment(progress.coerceIn(0f, 1f), WindStart, WindEnd))
    }

  /** The turns the supply hub has made for [wound] of the tape: it turns as the tape goes on. */
  fun windingTurns(wound: Float): Float = -WindTurns * wound.coerceIn(0f, 1f)

  fun picture(
    stage: TakeoverStage,
    progress: Float,
  ): PictureFrame {
    val label = labelRect(cassette(TakeoverStage.Converting, progress).pose)
    if (stage != TakeoverStage.Converting) return PictureFrame(label, 0f)
    val q = progress.coerceIn(0f, 1f)
    if (reducedMotion) {
      return PictureFrame(label, segment(q, 0f, ReducedPictureFadeIn) * (1f - segment(q, ReducedPictureFadeOut, 1f)))
    }
    val width = geometry.container.width * PictureWidthFraction
    val full = centeredRect(geometry.restCenter, width, width * PictureAspect)
    val shrink = Motion.EaseOut.transform(segment(q, PictureShrinkStart, PictureShrinkEnd))
    return PictureFrame(lerp(full, label, shrink), 1f - segment(q, PictureFadeStart, PictureFadeEnd))
  }

  fun nameReveal(
    stage: TakeoverStage,
    progress: Float,
  ): Float =
    if (stage == TakeoverStage.Converting) {
      segment(progress.coerceIn(0f, 1f), NameStart, NameEnd)
    } else {
      1f
    }

  /** The scale of star [index], which pops in during Converting and shrinks away in Seating. */
  fun starScale(
    index: Int,
    stage: TakeoverStage,
    progress: Float,
  ): Float {
    val q = progress.coerceIn(0f, 1f)
    return when (stage) {
      TakeoverStage.Converting -> {
        val start = StarStarts[index]
        if (reducedMotion) {
          if (q >= start) 1f else 0f
        } else {
          starPop.at(segment(q, start, start + StarPop))
        }
      }
      TakeoverStage.Seating -> {
        if (!geometry.afterConversion) 0f else 1f - segment(q, 0f, if (reducedMotion) 0f else StarShrinkEnd)
      }
      else -> {
        0f
      }
    }
  }

  fun labelRect(pose: CassettePose): Rect {
    val width = geometry.cassetteWidth * pose.scale
    val height = geometry.cassetteHeight * pose.scale
    val topLeft = pose.center - Offset(width / 2f, height / 2f)
    return Rect(
      topLeft + Offset(CassetteFaceLabel.left * width, CassetteFaceLabel.top * height),
      Size(CassetteFaceLabel.width * width, CassetteFaceLabel.height * height),
    )
  }

  private fun convertingCassette(q: Float): CassetteFrame {
    val scale = if (reducedMotion) 1f else mix(ArrivalScale, 1f, pop.at(segment(q, 0f, ShellPopEnd)))
    return CassetteFrame(CassettePose(geometry.restCenter, scale), alpha = 1f, lift = 1f, seated = false)
  }

  /**
   * A cassette from the shelf first slides out of its sleeve, on end, as its shadow opens. Then the
   * cassette glides to hover over the well, a little larger than it will lie and turning flat on
   * the way, drops into it as its shadow closes, and dips once as it settles on the spindles.
   */
  private fun seatingCassette(q: Float): CassetteFrame {
    if (reducedMotion) {
      val fadeIn = if (geometry.afterConversion) 1f else segment(q, 0f, ReducedCassetteFadeIn)
      val alpha = minOf(fadeIn, 1f - segment(q, ReducedFadeOutStart, 1f))
      return CassetteFrame(geometry.restPose(), alpha, lift = 1f, seated = false)
    }
    val start = geometry.startPose()
    val seated = geometry.seatedPose()
    val pull = Motion.EaseOut.transform(segment(q, 0f, GlideStart))
    val glide = Motion.EaseOut.transform(segment(q, GlideStart, GlideEnd))
    val drop = easeIn(segment(q, GlideEnd, DropEnd))
    val settle = sin(PI.toFloat() * segment(q, DropEnd, SettleEnd))
    val hover = mix(start.scale, seated.scale * HoverScale, glide)
    return CassetteFrame(
      pose =
        CassettePose(
          center = lerp(start.center + geometry.pullOut * pull, seated.center, glide),
          scale = mix(hover, seated.scale, drop) - seated.scale * SettleDip * settle,
          rotation = mix(start.rotation, 0f, glide),
        ),
      alpha = 1f,
      lift = (if (geometry.sleeve != null) pull else 1f) * (1f - drop),
      seated = q >= SettleEnd,
    )
  }
}

private fun easeIn(fraction: Float): Float = fraction * fraction * fraction

private fun easeBoth(fraction: Float): Float =
  if (fraction < 0.5f) {
    4f * fraction * fraction * fraction
  } else {
    val back = -2f * fraction + 2f
    1f - back * back * back / 2f
  }

/**
 * How far through the step's motion [progress] of its time is, counted in the direction the insert
 * runs, so an eject step reads the same curves backwards.
 */
private fun TakeoverStage.forwardProgress(progress: Float): Float {
  val clamped = progress.coerceIn(0f, 1f)
  val time = if (reversed) 1f - clamped else clamped
  return if (forward == TakeoverStage.Threading) threadingMotion(time) else time
}

private fun threadingMotion(time: Float): Float {
  val slow = ThreadingSlowMotion / ThreadingSlowTime
  // The speed after the blend, which is what brings the motion to 1 at the end of the step.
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
