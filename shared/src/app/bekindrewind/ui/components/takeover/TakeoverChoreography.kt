package app.bekindrewind.ui.components.takeover

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import app.bekindrewind.ui.components.CassetteFaceLabel
import app.bekindrewind.ui.theme.Motion
import kotlin.math.cos

private val ConvertingMillis =
  TakeoverStage.Converting.length.inWholeMilliseconds
    .toFloat()
private const val ArrivalScale = 0.6f
private const val ShellArrivesMillis = 150f
private const val PictureShrinkMillis = 400f
private const val PictureFadeStartMillis = 450f
private const val PictureFadeEndMillis = 750f
private const val NameStartMillis = 500f
private const val NameEndMillis = 800f
private const val PictureWidthFraction = 0.9f
private const val PictureAspect = 0.75f
private const val ReducedPictureFadeIn = 0.25f
private const val ReducedPictureFadeOut = 0.7f

private const val TipDegrees = 62f
private const val TipEnd = 0.3f
private const val TravelStart = 0.1f
private const val TravelEnd = 0.7f
private const val EnterStart = 0.7f
private const val EnterEnd = 0.92f
private const val FlapStart = 0.85f
private const val HoverGapFraction = 0.15f
private const val EmbedFraction = 0.1f
private const val DeckEntranceEnd = 0.3f
private const val SeatingFade = 0.2f
private const val ReducedSeatingFade = 0.5f
private const val ReducedFadeOutStart = 0.5f
private const val ReducedCassetteFadeIn = 0.2f
private const val ReducedFlapStart = 0.6f
private const val StarShrinkEnd = 0.2f

private val CurtainDrop: Easing = CubicBezierEasing(0.3f, 0f, 0.6f, 0.5f)

private val StarStartMillis = floatArrayOf(450f, 600f)

internal const val StarCount = 2

@Immutable
internal data class CassetteFrame(
  val pose: CassettePose,
  val alpha: Float,
  val clipBottom: Float?,
)

@Immutable
internal data class DeckFrame(
  val offsetY: Float,
  val alpha: Float,
  val flap: Float,
)

@Immutable
internal data class PictureFrame(
  val rect: Rect,
  val alpha: Float,
)

/**
 * All the timing and geometry of the takeover as pure functions of the step and its progress.
 * Unthreading and Unseating are Threading and Seating played backwards, so they share every curve
 * and the poses at the joins match by construction. Progress outside 0..1 is clamped.
 *
 * With [reducedMotion] nothing travels, tilts or springs: the grounds cross-fade, and the cassette
 * and deck stay where they rest.
 */
internal class TakeoverChoreography(
  val geometry: TakeoverGeometry,
  val reducedMotion: Boolean,
) {
  private val pop = SpringCurve(Motion.Pop, ConvertingMillis - ShellArrivesMillis)
  private val clunk =
    SpringCurve(Motion.Clunk, TakeoverStage.Seating.length.inWholeMilliseconds * (EnterEnd - EnterStart))
  private val flapClunk =
    SpringCurve(Motion.Clunk, TakeoverStage.Seating.length.inWholeMilliseconds * (1f - FlapStart))

  fun yellowAlpha(stage: TakeoverStage): Float =
    if (geometry.afterConversion && (stage == TakeoverStage.Converting || stage == TakeoverStage.Seating)) 1f else 0f

  fun magentaAlpha(
    stage: TakeoverStage,
    progress: Float,
  ): Float {
    val q = stage.forwardProgress(progress)
    return when (stage.forward) {
      TakeoverStage.Converting -> 0f
      TakeoverStage.Seating -> segment(q, 0f, if (reducedMotion) ReducedSeatingFade else SeatingFade)
      else -> if (reducedMotion) 1f - q else 1f
    }
  }

  /** How far down the magenta ground has dropped, in pixels; 0 covers the screen. */
  fun curtainOffset(
    stage: TakeoverStage,
    progress: Float,
  ): Float {
    if (reducedMotion || stage.forward != TakeoverStage.Threading) return 0f
    return CurtainDrop.transform(stage.forwardProgress(progress)) * geometry.container.height
  }

  fun deck(
    stage: TakeoverStage,
    progress: Float,
  ): DeckFrame {
    val q = stage.forwardProgress(progress)
    return when (stage.forward) {
      TakeoverStage.Converting -> {
        DeckFrame(offsetY = 0f, alpha = 0f, flap = 0f)
      }
      TakeoverStage.Seating -> {
        val entrance = Motion.EaseOut.transform(segment(q, 0f, DeckEntranceEnd))
        val flap =
          if (reducedMotion) {
            segment(q, ReducedFlapStart, 1f)
          } else {
            flapClunk.at(segment(q, FlapStart, 1f)).coerceIn(0f, 1f)
          }
        DeckFrame(
          offsetY = if (reducedMotion) 0f else (1f - entrance) * (geometry.container.height - geometry.deck.top),
          alpha = if (reducedMotion) entrance else 1f,
          flap = flap,
        )
      }
      else -> {
        DeckFrame(offsetY = 0f, alpha = 1f, flap = 1f)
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
      else -> CassetteFrame(seatedPose(), 1f, geometry.slot.top)
    }
  }

  fun picture(
    stage: TakeoverStage,
    progress: Float,
  ): PictureFrame {
    val label = labelRect(cassette(TakeoverStage.Converting, progress).pose)
    if (stage != TakeoverStage.Converting) return PictureFrame(label, 0f)
    val millis = progress.coerceIn(0f, 1f) * ConvertingMillis
    if (reducedMotion) {
      val q = progress.coerceIn(0f, 1f)
      return PictureFrame(label, segment(q, 0f, ReducedPictureFadeIn) * (1f - segment(q, ReducedPictureFadeOut, 1f)))
    }
    val width = geometry.container.width * PictureWidthFraction
    val full = centeredRect(geometry.restCenter, width, width * PictureAspect)
    val shrink = Motion.EaseOut.transform(segment(millis, 0f, PictureShrinkMillis))
    return PictureFrame(lerp(full, label, shrink), 1f - segment(millis, PictureFadeStartMillis, PictureFadeEndMillis))
  }

  fun nameReveal(
    stage: TakeoverStage,
    progress: Float,
  ): Float =
    if (stage == TakeoverStage.Converting) {
      segment(progress.coerceIn(0f, 1f) * ConvertingMillis, NameStartMillis, NameEndMillis)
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
        val start = StarStartMillis[index]
        if (reducedMotion) {
          if (q * ConvertingMillis >= start) 1f else 0f
        } else {
          SpringCurve(Motion.Pop, ConvertingMillis - start).at(segment(q * ConvertingMillis, start, ConvertingMillis))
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
    val scale =
      if (reducedMotion) {
        1f
      } else {
        mix(ArrivalScale, 1f, pop.at(segment(q * ConvertingMillis, ShellArrivesMillis, ConvertingMillis)))
      }
    return CassetteFrame(CassettePose(geometry.restCenter, scale, 0f), 1f, null)
  }

  private fun seatingCassette(q: Float): CassetteFrame {
    if (reducedMotion) {
      val fadeIn = if (geometry.afterConversion) 1f else segment(q, 0f, ReducedCassetteFadeIn)
      val alpha = minOf(fadeIn, 1f - segment(q, ReducedFadeOutStart, 1f))
      return CassetteFrame(geometry.restPose(), alpha, null)
    }
    val start = geometry.startPose()
    val tilt = TipDegrees * Motion.EaseOut.transform(segment(q, 0f, TipEnd))
    val travel = Motion.EaseOut.transform(segment(q, TravelStart, TravelEnd))
    val scale = mix(start.scale, geometry.slotScale, travel)
    val hoverY = hoverCenterY()
    val seatedY = seatedCenterY()
    val enter = clunk.at(segment(q, EnterStart, EnterEnd))
    val centerY =
      if (q < EnterStart) {
        mix(start.center.y, hoverY, travel)
      } else {
        mix(hoverY, seatedY, enter)
      }
    val centerX = mix(start.center.x, geometry.slot.center.x, travel)
    val deckOffset = deck(TakeoverStage.Seating, q).offsetY
    return CassetteFrame(
      pose = CassettePose(Offset(centerX, centerY), scale, tilt),
      alpha = 1f,
      clipBottom = geometry.slot.top + deckOffset,
    )
  }

  fun seatedPose(): CassettePose =
    CassettePose(Offset(geometry.slot.center.x, seatedCenterY()), geometry.slotScale, TipDegrees)

  private fun apparentHalfHeight(): Float =
    geometry.cassetteHeight * geometry.slotScale * cos(degreesToRadians(TipDegrees)) / 2f

  private fun hoverCenterY(): Float =
    geometry.slot.top - apparentHalfHeight() - geometry.cassetteHeight * geometry.slotScale * HoverGapFraction

  private fun seatedCenterY(): Float =
    geometry.slot.top + apparentHalfHeight() + geometry.cassetteHeight * geometry.slotScale * EmbedFraction
}

private fun TakeoverStage.forwardProgress(progress: Float): Float {
  val clamped = progress.coerceIn(0f, 1f)
  return if (reversed) 1f - clamped else clamped
}
