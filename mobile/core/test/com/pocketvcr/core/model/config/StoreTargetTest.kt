package com.pocketvcr.core.model.config

import com.pocketvcr.core.model.store.Pack
import com.pocketvcr.core.model.store.PackKind
import com.pocketvcr.core.model.store.StoreItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class StoreTargetTest {
  private val every: List<StoreTarget> =
    listOf(StoreTarget.Store, StoreTarget.Card, StoreTarget.OwnTheStore) +
      PackKind.entries.flatMap { listOf(StoreTarget.Category(it), StoreTarget.Bundle(it)) } +
      Pack.entries.filter { it.sold }.map { StoreTarget.OfPack(it) }

  @Test
  fun parse_everyForm_roundTrips() {
    every.forEach { assertEquals(it, StoreTarget.parse(it.text)) }
  }

  @Test
  fun text_eachForm_isTheDocumentsSpelling() {
    assertEquals("store", StoreTarget.Store.text)
    assertEquals("card", StoreTarget.Card.text)
    assertEquals("own_the_store", StoreTarget.OwnTheStore.text)
    assertEquals("kind:decks", StoreTarget.Category(PackKind.Decks).text)
    assertEquals("bundle:sleeves", StoreTarget.Bundle(PackKind.Sleeves).text)
    assertEquals("pack:HorrorSleeves", StoreTarget.OfPack(Pack.HorrorSleeves).text)
  }

  @Test
  fun parse_aNameThatIsNotAPack_isNull() {
    assertNull(StoreTarget.parse("pack:SciFiSleeves"))
    assertNull(StoreTarget.parse("pack:horrorsleeves"))
  }

  @Test
  fun parse_anIncludedPack_isNull() {
    assertNull(StoreTarget.parse("pack:Rental"))
    assertNull(StoreTarget.parse("pack:PlainSleeves"))
  }

  @Test
  fun parse_aMembersPack_isNull() {
    assertNull(StoreTarget.parse("pack:MembersCase"))
    assertNull(StoreTarget.parse("pack:MembersDeck"))
  }

  @Test
  fun parse_unknownForms_areNull() {
    assertNull(StoreTarget.parse("kind:tapes"))
    assertNull(StoreTarget.parse("bundle:"))
    assertNull(StoreTarget.parse("Store"))
    assertNull(StoreTarget.parse("gift_card"))
  }

  @Test
  fun item_placesAndThings_isNullOnlyForPlaces() {
    assertNull(StoreTarget.Store.item)
    assertNull(StoreTarget.Category(PackKind.Sounds).item)
    assertEquals(StoreItem.Card, StoreTarget.Card.item)
    assertEquals(StoreItem.OwnTheStore, StoreTarget.OwnTheStore.item)
    assertEquals(StoreItem.Bundle(PackKind.Formats), StoreTarget.Bundle(PackKind.Formats).item)
    assertEquals(StoreItem.OfPack(Pack.Cctv), StoreTarget.OfPack(Pack.Cctv).item)
  }
}
