package com.pocketvcr.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import com.pocketvcr.ui.components.takeover.DeckMetrics
import com.pocketvcr.ui.components.takeover.TakeoverGeometry
import com.pocketvcr.ui.components.takeover.overlayCassetteWidth
import com.pocketvcr.ui.components.takeover.seatedPose
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val FixedHeight = 114f
private const val WellInset = 11f
private const val Foot = 8f
private const val WideMin = 520f
private const val Tolerance = 0.01f

class DeckArrangementTest {
  @Test
  fun height_underTheWideWidth_isTheTallDecks() {
    val tall = deckHeightFor(412f, FixedHeight, WellInset, Foot, WideMin)

    assertEquals(deckHeightFor(412f, FixedHeight, WellInset), tall, Tolerance)
  }

  @Test
  fun height_atTheWideWidth_isTheWellBesideTheKeys() {
    val wide = deckHeightFor(772f, FixedHeight, WellInset, Foot, WideMin)

    assertTrue(wide < deckHeightFor(412f, FixedHeight, WellInset, Foot, WideMin), "a wide deck is the shorter one")
    assertTrue(wide < 772f / 3f)
  }

  @Test
  fun cassettePlace_inAWideDeck_isInTheWellAtItsLeft() {
    val place = cassettePlaceInDeck(772f, WellInset, WideMin)

    assertTrue(place.left > WellInset)
    assertTrue(place.right < 772f / 2f, "the well is under half the deck")
    assertTrue(place.bottom < deckHeightFor(772f, FixedHeight, WellInset, Foot, WideMin) - Foot)
  }

  @Test
  fun cassettePlace_underTheWideWidth_spansTheDeck() {
    val place = cassettePlaceInDeck(412f, WellInset, WideMin)

    assertTrue(place.right > 412f * 0.9f)
  }

  @Test
  fun takeover_withNoDeckYet_seatsTheCassetteInAWideDecksWell() {
    val metrics =
      DeckMetrics(FixedHeight, WellInset, defaultSideMargin = 24f, foot = Foot, wideMin = WideMin, cassetteMax = 360f)

    val geometry = TakeoverGeometry.of(Size(820f, 1180f), Offset.Zero, deckBounds = null, null, metrics, null)

    assertEquals(deckHeightFor(772f, FixedHeight, WellInset, Foot, WideMin), geometry.deck.height, Tolerance)
    assertTrue(geometry.seatedPose().center.x < geometry.deck.center.x, "the well is at the left of a wide deck")
    assertTrue(geometry.deck.contains(geometry.seatedPose().center))
  }

  @Test
  fun overlayCassette_onAPhone_isAShareOfItsWidth() {
    assertEquals(411f * 0.846f, overlayCassetteWidth(411f, max = 360f), Tolerance)
  }

  @Test
  fun overlayCassette_onAWideWindow_stopsAtItsWidest() {
    assertEquals(360f, overlayCassetteWidth(1280f, max = 360f), Tolerance)
  }

  @Test
  fun compactDeck_isShorterThanTheTallOneAndKeepsItsCassetteInItsWell() {
    val tall = deckHeightFor(412f, FixedHeight, WellInset, Foot, WideMin)
    val compact = deckHeightFor(412f, FixedHeight, WellInset, Foot, WideMin, compact = true)
    val place = cassettePlaceInDeck(412f, WellInset, WideMin, compact = true)

    assertTrue(compact < tall * 0.75f, "a compact deck gives a quarter of its height away")
    assertTrue(place.right < 412f * 0.6f, "the display is beside the well")
    assertTrue(place.bottom < compact - FixedHeight + WellInset)
  }

  @Test
  fun wideDeck_isTheSameWhetherOrNotItIsUnderATelevision() {
    assertEquals(
      deckHeightFor(772f, FixedHeight, WellInset, Foot, WideMin),
      deckHeightFor(772f, FixedHeight, WellInset, Foot, WideMin, compact = true),
      Tolerance,
    )
  }
}
