package com.pocketvcr.core.model.store

import com.pocketvcr.core.model.membership.Standing
import kotlin.test.Test
import kotlin.test.assertEquals

class PackChoiceTest {
  private val horror = Pack.HorrorSleeves
  private val recRoom = Pack.RecRoom
  private val gold = Pack.MembersDeck
  private val horrorPrice = DisplayPrice("$1.99")
  private val prices = StorePrices(mapOf(checkNotNull(horror.item) to horrorPrice))

  private fun choices(
    inUse: Pack? = null,
    ownership: Ownership = Ownership(),
    selling: Set<Pack> = emptySet(),
    prices: StorePrices? = this.prices,
    hasCard: Boolean = false,
    storeOpen: Boolean = false,
    values: List<Pack> = listOf(horror, recRoom),
  ) = packChoices(
    values,
    packOf = { it },
    inUse,
    Standing(hasCard = hasCard, ownership = ownership),
    storeOpen,
    selling,
    prices,
  )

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

  @Test
  fun packChoices_aMembersPackToAGuestWhileTheStoreIsOpen_isMembersOnly() {
    assertEquals(
      listOf(PackChoice(gold, usable = false, membersOnly = true)),
      choices(storeOpen = true, values = listOf(gold)),
    )
  }

  @Test
  fun packChoices_aMembersPackToAGuestWhereTheStoreIsClosed_isLeftOut() {
    assertEquals(emptyList(), choices(values = listOf(gold)))
  }

  @Test
  fun packChoices_aMembersPackToAMember_isUsable() {
    assertEquals(listOf(PackChoice(gold, usable = true)), choices(hasCard = true, values = listOf(gold)))
  }

  @Test
  fun packChoices_aMembersPackToTheOwnerOfTheStore_isUsable() {
    assertEquals(
      listOf(PackChoice(gold, usable = true)),
      choices(ownership = Ownership(ownsTheStore = true), values = listOf(gold)),
    )
  }

  @Test
  fun packChoices_aMembersPackInUseAfterARefund_isUsable() {
    assertEquals(
      listOf(PackChoice(gold, usable = true)),
      choices(inUse = gold, storeOpen = true, values = listOf(gold)),
    )
  }
}
