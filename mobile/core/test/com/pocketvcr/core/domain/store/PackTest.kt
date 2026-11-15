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
    assertEquals(18, StoreItem.all.size)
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
