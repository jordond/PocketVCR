package com.pocketvcr.core.model.membership

import com.pocketvcr.core.model.store.Ownership
import com.pocketvcr.core.model.store.Pack
import com.pocketvcr.core.model.store.StoreItem
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

private val Today = LocalDate(2026, 11, 15)
private val Earlier = LocalDate(2026, 3, 2)
private val Betamax = StoreItem.OfPack(Pack.Betamax)

class ItemHoldingTest {
  @Test
  fun holdingOf_aGuest_isNotOwnedForEveryItem() {
    assertEquals(setOf(ItemHolding.NotOwned), StoreItem.all.mapTo(mutableSetOf()) { Standing().holdingOf(it) })
  }

  @Test
  fun holdingOf_theCardWhenTheStoreIsOwned_isNotOwned() {
    val owner = StandingPreset.Owner.standing(Today)

    assertEquals(ItemHolding.NotOwned, owner.holdingOf(StoreItem.Card))
    assertEquals(ItemHolding.Owned, owner.holdingOf(StoreItem.OwnTheStore))
  }

  @Test
  fun with_theCardOwned_makesAMemberDatedToday() {
    val standing = Standing().with(StoreItem.Card, ItemHolding.Owned, Today)

    assertTrue(standing.isMember)
    assertEquals(Today, standing.memberSince)
  }

  @Test
  fun with_theCardOwnedByADatedStanding_keepsItsDate() {
    val standing = Standing(memberSince = Earlier).with(StoreItem.Card, ItemHolding.Owned, Today)

    assertEquals(Earlier, standing.memberSince)
  }

  @Test
  fun with_aPackOwned_ownsOnlyThatPackAndGivesNoDate() {
    val standing = Standing().with(Betamax, ItemHolding.Owned, Today)

    assertEquals(Ownership(packs = setOf(Pack.Betamax)), standing.ownership)
    assertFalse(standing.isMember)
    assertNull(standing.memberSince)
  }

  @Test
  fun with_anOwnedItemOnHold_isHeldAndNoLongerOwned() {
    val standing = Standing(hasCard = true).with(StoreItem.Card, ItemHolding.OnHold, Today)

    assertEquals(ItemHolding.OnHold, standing.holdingOf(StoreItem.Card))
    assertTrue(standing.pending)
    assertFalse(standing.isMember)
  }

  @Test
  fun with_aHeldItemOwned_endsTheHold() {
    val standing = Standing(holds = setOf(Betamax)).with(Betamax, ItemHolding.Owned, Today)

    assertEquals(emptySet(), standing.holds)
    assertTrue(standing.owns(Pack.Betamax))
  }

  @Test
  fun with_everyItemInTurn_readsBackAsItWasSet() {
    StoreItem.all.forEach { item ->
      ItemHolding.entries.forEach { holding ->
        assertEquals(holding, Standing().with(item, holding, Today).holdingOf(item), "$item as $holding")
      }
    }
  }

  @Test
  fun presets_memberHoldsTheCardOwnerTheStoreAndGuestNothing() {
    assertEquals(setOf<StoreItem>(StoreItem.Card), StandingPreset.Member.standing(Today).items)
    assertEquals(setOf<StoreItem>(StoreItem.OwnTheStore), StandingPreset.Owner.standing(Today).items)
    assertEquals(Standing(), StandingPreset.Guest.standing(Today))
  }
}
