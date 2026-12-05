package com.pocketvcr.core.model.store

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private val Included = Pack.entries.filter { it.included }.toSet()

class StoreOffersTest {
  @Test
  fun sold_ofAKind_leavesOutTheIncludedAndTheUnlisted() {
    val stocked = setOf(Pack.Rental, Pack.Combo, Pack.RecRoom, Pack.Betamax)

    assertEquals(listOf(Pack.RecRoom, Pack.Combo), stocked.sold(PackKind.Decks))
    assertEquals(listOf(Pack.Betamax), stocked.sold(PackKind.Formats))
    assertEquals(emptyList(), stocked.sold(PackKind.Sounds))
  }

  @Test
  fun offersTheStore_belowFourPacksListed_isFalse() {
    assertFalse(Included.offersTheStore())
    assertFalse((Included + setOf(Pack.Combo, Pack.RecRoom, Pack.Betamax)).offersTheStore())
    assertTrue((Included + setOf(Pack.Combo, Pack.RecRoom, Pack.Betamax, Pack.Hi8)).offersTheStore())
  }

  @Test
  fun offersBundle_oneOfTheKindSold_isFalse() {
    assertFalse((Included + Pack.Combo).offersBundle(PackKind.Decks, Ownership()))
    assertTrue((Included + setOf(Pack.Combo, Pack.RecRoom)).offersBundle(PackKind.Decks, Ownership()))
  }

  @Test
  fun offersBundle_everyPackOfTheKindOwned_isFalse() {
    val stocked = Included + setOf(Pack.Combo, Pack.RecRoom)

    assertFalse(
      stocked.offersBundle(PackKind.Decks, Ownership(packs = setOf(Pack.Combo, Pack.RecRoom))),
    )
    assertTrue(stocked.offersBundle(PackKind.Decks, Ownership(packs = setOf(Pack.Combo))))
  }

  @Test
  fun sellsAny_onlyWhileAPackOfTheKindIsNotOwned() {
    val stocked = Included + Pack.Combo

    assertTrue(stocked.sellsAny(PackKind.Decks, Ownership()))
    assertFalse(stocked.sellsAny(PackKind.Decks, Ownership(packs = setOf(Pack.Combo))))
    assertFalse(stocked.sellsAny(PackKind.Formats, Ownership()))
  }

  @Test
  fun offers_withTheMembersPacksStocked_neitherSellNorCountThem() {
    val stocked = Included + setOf(Pack.Combo, Pack.MembersDeck, Pack.MembersCase, Pack.Betamax, Pack.Hi8)

    assertEquals(listOf(Pack.Combo), stocked.sold(PackKind.Decks))
    assertEquals(emptyList(), stocked.sold(PackKind.Sleeves))
    assertFalse(stocked.offersTheStore())
    assertFalse(stocked.offersBundle(PackKind.Decks, Ownership()))
    assertFalse(stocked.sellsAny(PackKind.Sleeves, Ownership()))
  }
}
