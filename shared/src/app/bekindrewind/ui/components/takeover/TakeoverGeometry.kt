package app.bekindrewind.ui.components.takeover

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size

private const val CassetteWidthFraction = 0.72f
private const val CassetteAspect = 103f / 187f
private const val RestCenterYFraction = 0.4f
private const val SlotFill = 0.9f
private const val DefaultDeckCenterYFraction = 0.72f
private const val MinimumOriginScale = 0.1f

/** The measurements of a deck that the overlay draws before the host has said where the real one is, in pixels. */
@Immutable
internal data class DeckMetrics(
  val defaultHeight: Float,
  val defaultSideMargin: Float,
)

/**
 * Everything the choreography needs to know about the screen, in the overlay's own pixels: its
 * [container] size, where the [deck] and its [slot] are, where the cassette starts when it comes
 * from the shelf ([origin]) and whether the run began with the conversion step.
 */
@Immutable
internal data class TakeoverGeometry(
  val container: Size,
  val deck: Rect,
  val slot: Rect,
  val origin: Rect?,
  val afterConversion: Boolean,
) {
  val cassetteWidth: Float = container.width * CassetteWidthFraction
  val cassetteHeight: Float = cassetteWidth * CassetteAspect
  val restCenter: Offset = Offset(container.width / 2f, container.height * RestCenterYFraction)
  val slotScale: Float = if (cassetteWidth > 0f) slot.width * SlotFill / cassetteWidth else 1f

  companion object {
    /**
     * Converts the bounds the host reports in root coordinates into the overlay's own, which start
     * at [rootOffset]. Without [deckBounds] a deck is centred near the bottom of the screen.
     * [slotInDeck] is the slot as the deck measured it, inside the deck's own bounds. Until the deck
     * has been laid out the whole deck stands in for it.
     */
    fun of(
      container: Size,
      rootOffset: Offset,
      deckBounds: Rect?,
      origin: Rect?,
      afterConversion: Boolean,
      metrics: DeckMetrics,
      slotInDeck: Rect?,
    ): TakeoverGeometry {
      val deck =
        deckBounds?.translate(-rootOffset)
          ?: centeredRect(
            center = Offset(container.width / 2f, container.height * DefaultDeckCenterYFraction),
            width = (container.width - 2f * metrics.defaultSideMargin).coerceAtLeast(0f),
            height = metrics.defaultHeight,
          )
      return TakeoverGeometry(
        container,
        deck,
        slotInDeck?.translate(deck.topLeft) ?: deck,
        origin?.translate(-rootOffset),
        afterConversion,
      )
    }
  }
}

internal fun centeredRect(
  center: Offset,
  width: Float,
  height: Float,
): Rect = Rect(center - Offset(width / 2f, height / 2f), Size(width, height))

@Immutable
internal data class CassettePose(
  val center: Offset,
  val scale: Float,
  val tiltDegrees: Float,
)

internal fun TakeoverGeometry.restPose(): CassettePose = CassettePose(restCenter, 1f, 0f)

internal fun TakeoverGeometry.shelfPose(): CassettePose =
  origin?.takeIf { cassetteWidth > 0f }?.let {
    CassettePose(it.center, (it.width / cassetteWidth).coerceAtLeast(MinimumOriginScale), 0f)
  } ?: CassettePose(Offset(container.width / 2f, container.height + cassetteHeight), 1f, 0f)

internal fun TakeoverGeometry.startPose(): CassettePose = if (afterConversion) restPose() else shelfPose()
