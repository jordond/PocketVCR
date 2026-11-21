package com.pocketvcr.ui.components.takeover

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import com.pocketvcr.ui.components.CassetteOnEndDegrees
import com.pocketvcr.ui.components.SleeveOrigin
import com.pocketvcr.ui.components.cassettePlaceInDeck
import com.pocketvcr.ui.components.deckHeightFor

/** The width of the cassette that the takeover and the taping lay out, as a share of the screen's width. */
private const val CassetteWidthFraction: Float = 0.846f
internal const val CassetteAspect: Float = 103f / 187f
private const val RestCenterYFraction = 0.474f
private const val DefaultDeckCenterYFraction = 0.72f
private const val MinimumOriginScale = 0.1f

/**
 * The width of the cassette that the takeover and the taping lay out in a window [containerWidth]
 * wide: a share of a phone's width, and no more than [max] in a window wider than a phone, where
 * that share would be larger than the window is tall and many times the size it has in the well
 *.
 */
internal fun overlayCassetteWidth(
  containerWidth: Float,
  max: Float,
): Float = minOf(containerWidth * CassetteWidthFraction, max)

/**
 * The width of the stage the overlays set their decoration out on: the window's on a phone, and
 * the width of the phone that [overlayCassetteWidth] would fill in a wider window.
 */
internal fun overlayStageWidth(
  containerWidth: Float,
  cassetteMax: Float,
): Float = overlayCassetteWidth(containerWidth, cassetteMax) / CassetteWidthFraction

/**
 * The measurements of a deck that the overlay draws before the host has said where the real one
 * is, in pixels: the part of its height that does not grow with its width, how far its well is
 * from its sides, how far the deck is from the sides of the screen, its [foot], and the width
 * from which it is wide ([wideMin], D224). [cassetteMax] is the widest the overlay's cassette is.
 */
@Immutable
internal data class DeckMetrics(
  val fixedHeight: Float,
  val wellInset: Float,
  val defaultSideMargin: Float,
  val foot: Float = 0f,
  val wideMin: Float = Float.POSITIVE_INFINITY,
  val cassetteMax: Float = Float.POSITIVE_INFINITY,
  /** The deck is under a television that stands on it, so it is compact where it is not wide. */
  val compact: Boolean = false,
)

/**
 * Everything the choreography needs to know about the screen, in the overlay's own pixels: its
 * [container] size, where the [deck] is and the [place] in its well where a cassette lies, and the
 * sleeve on the shelf that the cassette is pulled out of ([origin]).
 */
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

  /** The scale at which the cassette is as large as its place in the well. */
  val seatedScale: Float = if (cassetteWidth > 0f) place.width / cassetteWidth else 1f

  /** The sleeve the tape is pulled out of. */
  val sleeve: SleeveOrigin? = origin.takeIf { cassetteWidth > 0f }

  /** How far the cassette slides before none of it is under its sleeve. */
  val pullOut: Offset = sleeve?.let { Offset(it.sleeve.right - it.cassette.left, 0f) } ?: Offset.Zero

  companion object {
    /**
     * Converts the bounds the host reports in root coordinates into the overlay's own, which start
     * at [rootOffset]. Without [deckBounds] a deck is centred near the bottom of the screen.
     * [placeInDeck] is the cassette's place as the deck measured it, inside the deck's own bounds.
     * Until the deck has been laid out the place is worked out from the deck's proportions.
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

internal fun centeredRect(
  center: Offset,
  width: Float,
  height: Float,
): Rect = Rect(center - Offset(width / 2f, height / 2f), Size(width, height))

/** [rotation] is in degrees. A cassette in a sleeve stands on end, at [CassetteOnEndDegrees]. */
@Immutable
internal data class CassettePose(
  val center: Offset,
  val scale: Float,
  val rotation: Float = 0f,
)

/** Where the cassette is with reduced motion, which does not move it. */
internal fun TakeoverGeometry.restPose(): CassettePose = CassettePose(restCenter, 1f)

/**
 * The cassette as it is in its sleeve on the shelf: on end, its long side as tall as the origin's
 * cassette. With no origin it lies flat below the bottom of the screen.
 */
internal fun TakeoverGeometry.shelfPose(): CassettePose =
  origin?.takeIf { cassetteWidth > 0f }?.sleevedPose(cassetteWidth)
    ?: CassettePose(Offset(container.width / 2f, container.height + cassetteHeight), 1f)

/** The cassette in this sleeve, for an overlay whose cassette is [cassetteWidth] wide at scale 1. */
internal fun SleeveOrigin.sleevedPose(cassetteWidth: Float): CassettePose =
  CassettePose(
    center = cassette.center,
    scale = (cassette.height / cassetteWidth).coerceAtLeast(MinimumOriginScale),
    rotation = CassetteOnEndDegrees,
  )

internal fun TakeoverGeometry.seatedPose(): CassettePose = CassettePose(place.center, seatedScale)
