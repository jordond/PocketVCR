package com.pocketvcr.core.model.store

import com.pocketvcr.core.model.membership.Standing
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PackTest {
  @Test
  fun of_everyKind_isOneIncludedPackThenFourSoldThenTheMembersOnes() {
    PackKind.entries.forEach { kind ->
      val packs = Pack.of(kind)
      assertTrue(packs.first().included, "$kind")
      assertEquals(4, packs.drop(1).takeWhile { it.sold }.size, "$kind")
      assertTrue(packs.drop(5).all { it.members }, "$kind")
    }
  }

  @Test
  fun members_isTheCaseAndTheGoldDeck() {
    assertEquals(listOf(Pack.MembersDeck, Pack.MembersCase), Pack.entries.filter { it.members })
    assertTrue(Pack.entries.none { it.members && (it.included || it.sold || it.product != null) })
  }

  @Test
  fun item_ofAMembersPack_isNotSold() {
    assertNull(Pack.MembersCase.item)
    assertFailsWith<IllegalArgumentException> { StoreItem.OfPack(Pack.MembersDeck) }
    assertTrue(StoreItem.all.none { it is StoreItem.OfPack && it.pack.members })
  }

  @Test
  fun owns_aMembersPack_isNeverAnOwnershipsToGive() {
    val everything = Ownership(packs = Pack.entries.toSet(), ownsTheStore = true, bundles = PackKind.entries.toSet())
    assertFalse(everything.owns(Pack.MembersDeck))
    assertFalse(everything.owns(Pack.MembersCase))
    assertTrue(everything.items.none { it is StoreItem.OfPack && it.pack.members })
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
    assertTrue(Pack.entries.all(Standing(ownership = Ownership(ownsTheStore = true))::owns))
  }

  @Test
  fun item_ofAnIncludedPack_isNotSold() {
    assertNull(Pack.Vhs.item)
    assertFailsWith<IllegalArgumentException> { StoreItem.OfPack(Pack.Vhs) }
  }

  @Test
  fun available_isEveryPackButTheMembersOnes() {
    assertTrue(Pack.entries.filterNot { it.members }.all { it.available })
  }
}
