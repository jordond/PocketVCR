package com.pocketvcr.core.model.store

import kotlin.test.Test
import kotlin.test.assertEquals

class PackChoiceTest {
  private val horror = Pack.HorrorSleeves
  private val recRoom = Pack.RecRoom
  private val horrorPrice = DisplayPrice("$1.99")
  private val prices = StorePrices(mapOf(checkNotNull(horror.item) to horrorPrice))

  private fun choices(
    inUse: Pack? = null,
    ownership: Ownership = Ownership(),
    selling: Set<Pack> = emptySet(),
    prices: StorePrices? = this.prices,
  ) = packChoices(listOf(horror, recRoom), packOf = { it }, inUse, ownership, selling, prices)

  @Test
  fun packChoices_owned_isUsableWithNoPrice() {
    assertEquals(
      listOf(PackChoice(horror, usable = true)),
      choices(ownership = Ownership(packs = setOf(horror))),
    )
  }

  @Test
  fun packChoices_soldAndNotOwned_isNotUsableAndCarriesItsPrice() {
    assertEquals(listOf(PackChoice(horror, usable = false, price = horrorPrice)), choices(selling = setOf(horror)))
  }

  @Test
  fun packChoices_soldBeforeTheStoreHasAnswered_hasNoPrice() {
    assertEquals(listOf(PackChoice(horror, usable = false)), choices(selling = setOf(horror), prices = null))
  }

  @Test
  fun packChoices_inUseThoughNoLongerOwnedOrSold_isUsable() {
    assertEquals(listOf(PackChoice(recRoom, usable = true)), choices(inUse = recRoom))
  }

  @Test
  fun packChoices_neitherOwnedInUseNorSold_isLeftOut() {
    assertEquals(emptyList(), choices())
  }

  @Test
  fun packChoices_ownedAndSold_isUsableInTheirOrder() {
    assertEquals(
      listOf(PackChoice(horror, usable = true), PackChoice(recRoom, usable = true)),
      choices(ownership = Ownership(ownsTheStore = true), selling = setOf(horror)),
    )
  }
}
