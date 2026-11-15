package com.pocketvcr.feature.membership.ui

import com.pocketvcr.core.domain.membership.Standing
import com.pocketvcr.core.domain.membership.StorePrices
import com.pocketvcr.core.domain.store.Ownership
import com.pocketvcr.core.domain.store.Pack
import com.pocketvcr.core.domain.store.PackKind
import com.pocketvcr.core.domain.store.StoreItem
import com.pocketvcr.core.platform.billing.DisplayPrice
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

private val Price = DisplayPrice("$1.99")
private val Combo = StoreItem.OfPack(Pack.Combo)
private val Loaded = Prices.Loaded(StorePrices(mapOf(Combo to Price)))

class ItemStandingTest {
  @Test
  fun packStanding_anIncludedPack_isIncluded() {
    assertEquals(ItemStanding.Included, packStanding(Pack.Rental, Standing(), Prices.Unavailable))
  }

  @Test
  fun packStanding_aPackOnSale_isItsPrice() {
    assertEquals(ItemStanding.Price(Price), packStanding(Pack.Combo, Standing(), Loaded))
  }

  @Test
  fun packStanding_aPackTheStoreDoesNotSell_isNotSold() {
    assertEquals(ItemStanding.NotSold, packStanding(Pack.RecRoom, Standing(), Loaded))
  }

  @Test
  fun packStanding_aBoughtPack_isYours() {
    val standing = Standing(ownership = Ownership(packs = setOf(Pack.Combo)))

    assertEquals(ItemStanding.Yours, packStanding(Pack.Combo, standing, Prices.Loading))
  }

  @Test
  fun packStanding_withTheStoreOwned_isYours() {
    val standing = Standing(ownership = Ownership(ownsTheStore = true))

    assertEquals(ItemStanding.Yours, packStanding(Pack.RecRoom, standing, Loaded))
  }

  @Test
  fun packStanding_onHold_isOnHold() {
    assertEquals(ItemStanding.OnHold, packStanding(Pack.Combo, Standing(holds = setOf(Combo)), Loaded))
  }

  @Test
  fun itemStanding_whileTheStoreIsSilent_isLoadingThenNothing() {
    assertEquals(ItemStanding.Loading, itemStanding(Combo, Standing(), Prices.Loading))
    assertNull(itemStanding(Combo, Standing(), Prices.Unavailable))
  }

  @Test
  fun itemStanding_theCardToAnOwner_isYours() {
    val standing = Standing(ownership = Ownership(ownsTheStore = true))

    assertEquals(ItemStanding.Yours, itemStanding(StoreItem.Card, standing, Loaded))
  }

  @Test
  fun sold_ofAKind_leavesOutTheIncludedAndTheUnlisted() {
    val stocked = setOf(Pack.Rental, Pack.Combo, Pack.RecRoom, Pack.Betamax)

    assertEquals(listOf(Pack.RecRoom, Pack.Combo), stocked.sold(PackKind.Decks))
    assertEquals(listOf(Pack.Betamax), stocked.sold(PackKind.Formats))
    assertEquals(emptyList(), stocked.sold(PackKind.Sounds))
  }

  @Test
  fun packCount_ofAKind_countsWhatIsOwned() {
    val sold = Pack.entries.toSet().sold(PackKind.Decks)

    assertEquals(PackCount.Packs(4), packCount(sold, Standing()))
    assertEquals(
      PackCount.Some(1, 4),
      packCount(sold, Standing(ownership = Ownership(packs = setOf(Pack.Combo, Pack.Betamax)))),
    )
    assertEquals(PackCount.AllYours, packCount(sold, Standing(ownership = Ownership(ownsTheStore = true))))
    assertEquals(PackCount.ComingSoon, packCount(emptyList(), Standing()))
  }

  @Test
  fun offersTheStore_belowFourPacksListed_isFalse() {
    val included = Pack.entries.filter { it.included }.toSet()

    assertFalse(included.offersTheStore())
    assertFalse((included + setOf(Pack.Combo, Pack.RecRoom, Pack.Betamax)).offersTheStore())
    assertTrue((included + setOf(Pack.Combo, Pack.RecRoom, Pack.Betamax, Pack.Hi8)).offersTheStore())
  }

  @Test
  fun packStanding_thePackChosenNow_isInUse() {
    val inUse = setOf(Pack.Rental, Pack.Combo)

    assertEquals(ItemStanding.InUse, packStanding(Pack.Rental, Standing(), Loaded, inUse))
    assertEquals(ItemStanding.InUse, packStanding(Pack.Combo, Standing(), Loaded, inUse))
    assertEquals(ItemStanding.Included, packStanding(Pack.Vhs, Standing(), Loaded, inUse))
  }
}
