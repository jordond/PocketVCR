package com.pocketvcr.core.domain.store

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PackTest {
  @Test
  fun of_everyKind_isOneIncludedPackThenFourSold() {
    PackKind.entries.forEach { kind ->
      val packs = Pack.of(kind)
      assertEquals(5, packs.size, "$kind")
      assertTrue(packs.first().included, "$kind")
      assertTrue(packs.drop(1).none { it.included }, "$kind")
    }
  }

  @Test
  fun product_ofEverySoldItem_isItsOwn() {
    assertEquals(
      StoreItem.all.size,
      StoreItem.all
        .map { it.product }
        .toSet()
        .size,
    )
    assertEquals(22, StoreItem.all.size)
  }

  @Test
  fun product_ofABundle_namesItsKind() {
    assertEquals(ProductId("bundle_decks"), StoreItem.Bundle(PackKind.Decks).product)
    assertEquals(ProductId("bundle_sounds"), StoreItem.Bundle(PackKind.Sounds).product)
  }

  @Test
  fun owns_aBundle_isEveryPackOfItsKindOnly() {
    val formats = Ownership(bundles = setOf(PackKind.Formats))
    assertTrue(Pack.of(PackKind.Formats).all(formats::owns))
    assertFalse(formats.owns(Pack.HorrorSleeves))
  }

  @Test
  fun owns_aDeck_bringsItsSoundsOnly() {
    val recRoom = Ownership(packs = setOf(Pack.RecRoom))
    assertTrue(recRoom.owns(Pack.TopLoaderSounds))
    assertFalse(recRoom.owns(Pack.ComboSounds))
    assertTrue(Ownership(bundles = setOf(PackKind.Decks)).owns(Pack.EditBaySounds))
    assertFalse(Ownership(packs = setOf(Pack.TopLoaderSounds)).owns(Pack.RecRoom))
  }

  @Test
  fun deck_ofEverySoldSoundPack_isADeckPack() {
    Pack.of(PackKind.Sounds).filterNot { it.included }.forEach { assertEquals(PackKind.Decks, it.deck?.kind, "$it") }
  }

  @Test
  fun owns_anIncludedPack_isTrueForAnyone() {
    assertTrue(Ownership().owns(Pack.Rental))
    assertFalse(Ownership().owns(Pack.RecRoom))
  }

  @Test
  fun owns_aBoughtPack_isTrueForThatPackOnly() {
    val ownership = Ownership(packs = setOf(Pack.Betamax))

    assertTrue(ownership.owns(Pack.Betamax))
    assertFalse(ownership.owns(Pack.Hi8))
  }

  @Test
  fun owns_withTheStoreOwned_isTrueForEveryPack() {
    assertTrue(Pack.entries.all(Ownership(ownsTheStore = true)::owns))
  }

  @Test
  fun item_ofAnIncludedPack_isNotSold() {
    assertNull(Pack.Vhs.item)
    assertFailsWith<IllegalArgumentException> { StoreItem.OfPack(Pack.Vhs) }
  }

  @Test
  fun available_isEveryPack() {
    assertTrue(Pack.entries.all { it.available })
  }
}
