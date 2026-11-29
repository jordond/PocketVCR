package com.pocketvcr.ui.takeover

import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import com.pocketvcr.ui.drawing.centeredRect
import com.pocketvcr.ui.hardware.deck.cassettePlaceInDeck
import com.pocketvcr.ui.hardware.deck.deckHeightFor
import com.pocketvcr.ui.sleeve.CassetteOnEndDegrees
import com.pocketvcr.ui.sleeve.SleeveOrigin

private const val CassetteWidthFraction: Float = 0.846f
internal const val CassetteAspect: Float = 103f / 187f
private const val RestCenterYFraction = 0.474f
private const val DefaultDeckCenterYFraction = 0.72f
private const val MinimumOriginScale = 0.1f

/**
 * Caps the width at [max] in a window wider than a phone, where a share of the width would be larger than the window
 * is tall and many times the size the cassette has in the well.
 */
internal fun overlayCassetteWidth(
  containerWidth: Float,
  max: Float,
): Float = minOf(containerWidth * CassetteWidthFraction, max)

/**
 * Gives the window's width on a phone, and in a wider window the width of the phone that [overlayCassetteWidth] would
 * fill.
 */
internal fun overlayStageWidth(
  containerWidth: Float,
  cassetteMax: Float,
): Float = overlayCassetteWidth(containerWidth, cassetteMax) / CassetteWidthFraction

/**
 * Holds pixels, for the deck the overlay draws before the host has said where the real one is.
 */
@Immutable
internal data class DeckMetrics(
  val fixedHeight: Float,
  val wellInset: Float,
  val defaultSideMargin: Float,
  val foot: Float = 0f,
  val wideMin: Float = Float.POSITIVE_INFINITY,
  val cassetteMax: Float = Float.POSITIVE_INFINITY,
  /**
   * Means a television stands on the deck, so it is compact where it is not wide.
   */
  val compact: Boolean = false,
)

@Immutable
internal data class TakeoverGeometry(
  val container: Size,
  val deck: Rect,
  val place: Rect,
  val origin: SleeveOrigin?,
  val cassetteMax: Float = Float.POSITIVE_INFINITY,
) {
  val cassetteWidth: Float = overlayCassetteWidth(container.width, cassetteMax)
  val cassetteHeight: Float = cassetteWidth * CassetteAspect
  val restCenter: Offset = Offset(container.width / 2f, container.height * RestCenterYFraction)

  val seatedScale: Float = if (cassetteWidth > 0f) place.width / cassetteWidth else 1f

  val sleeve: SleeveOrigin? = origin.takeIf { cassetteWidth > 0f }

  val pullOut: Offset = sleeve?.let { Offset(it.sleeve.right - it.cassette.left, 0f) } ?: Offset.Zero

  companion object {
    /**
     * Converts root coordinates into the overlay's own, which start at [rootOffset]. Without [deckBounds] a deck is
     * centred near the bottom of the screen. [placeInDeck] is inside the deck's own bounds, and until the deck has
     * been laid out it is worked out from the deck's proportions.
     */
    fun of(
      container: Size,
      rootOffset: Offset,
      deckBounds: Rect?,
      origin: SleeveOrigin?,
      metrics: DeckMetrics,
      placeInDeck: Rect?,
    ): TakeoverGeometry {
      val deck =
        deckBounds?.translate(-rootOffset) ?: run {
          val width = (container.width - 2f * metrics.defaultSideMargin).coerceAtLeast(0f)
          centeredRect(
            center = Offset(container.width / 2f, container.height * DefaultDeckCenterYFraction),
            width = width,
            height =
              deckHeightFor(
                width,
                metrics.fixedHeight,
                metrics.wellInset,
                metrics.foot,
                metrics.wideMin,
                metrics.compact,
              ),
          )
        }
      val place = placeInDeck ?: cassettePlaceInDeck(deck.width, metrics.wellInset, metrics.wideMin, metrics.compact)
      return TakeoverGeometry(
        container,
        deck,
        place.translate(deck.topLeft),
        origin?.translate(-rootOffset),
        metrics.cassetteMax,
      )
    }
  }
}

/**
 * Holds [rotation] in degrees. A cassette in a sleeve stands on end, at [CassetteOnEndDegrees].
 */
@Immutable
internal data class CassettePose(
  val center: Offset,
  val scale: Float,
  val rotation: Float = 0f,
)

internal fun TakeoverGeometry.restPose(): CassettePose = CassettePose(restCenter, 1f)

/**
 * Lays the cassette flat below the bottom of the screen when there is no origin.
 */
internal fun TakeoverGeometry.shelfPose(): CassettePose =
  origin?.takeIf { cassetteWidth > 0f }?.sleevedPose(cassetteWidth)
    ?: CassettePose(Offset(container.width / 2f, container.height + cassetteHeight), 1f)

internal fun SleeveOrigin.sleevedPose(cassetteWidth: Float): CassettePose =
  CassettePose(
    center = cassette.center,
    scale = (cassette.height / cassetteWidth).coerceAtLeast(MinimumOriginScale),
    rotation = CassetteOnEndDegrees,
  )

internal fun TakeoverGeometry.seatedPose(): CassettePose = CassettePose(place.center, seatedScale)

/**
 * Reads [frame] only while drawing, so a new frame does not recompose.
 */
internal fun Modifier.posedAs(frame: () -> CassetteFrame): Modifier =
  graphicsLayer {
    val cassette = frame()
    translationX = cassette.pose.center.x - size.width / 2f
    translationY = cassette.pose.center.y - size.height / 2f
    scaleX = cassette.pose.scale
    scaleY = cassette.pose.scale
    rotationZ = cassette.pose.rotation
    alpha = cassette.alpha
  }
