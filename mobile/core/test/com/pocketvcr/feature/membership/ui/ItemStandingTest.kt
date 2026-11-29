package com.pocketvcr.feature.membership.ui

import com.pocketvcr.core.domain.store.PricesState
import com.pocketvcr.core.model.membership.Standing
import com.pocketvcr.core.model.store.DisplayPrice
import com.pocketvcr.core.model.store.Ownership
import com.pocketvcr.core.model.store.Pack
import com.pocketvcr.core.model.store.PackKind
import com.pocketvcr.core.model.store.StoreItem
import com.pocketvcr.core.model.store.StorePrices
import com.pocketvcr.core.model.store.sold
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

private val Price = DisplayPrice("$1.99")
private val Combo = StoreItem.OfPack(Pack.Combo)
private val Loaded = PricesState.Loaded(StorePrices(mapOf(Combo to Price)))

class ItemStandingTest {
  @Test
  fun packStanding_anIncludedPack_isIncluded() {
    assertEquals(ItemStanding.Included, packStanding(Pack.Rental, Standing(), PricesState.Unavailable))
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

    assertEquals(ItemStanding.Yours, packStanding(Pack.Combo, standing, PricesState.Loading))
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
    assertEquals(ItemStanding.Loading, itemStanding(Combo, Standing(), PricesState.Loading))
    assertNull(itemStanding(Combo, Standing(), PricesState.Unavailable))
  }

  @Test
  fun itemStanding_theCardToAnOwner_isYours() {
    val standing = Standing(ownership = Ownership(ownsTheStore = true))

    assertEquals(ItemStanding.Yours, itemStanding(StoreItem.Card, standing, Loaded))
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
  fun packStanding_thePackChosenNow_isInUse() {
    val inUse = setOf(Pack.Rental, Pack.Combo)

    assertEquals(ItemStanding.InUse, packStanding(Pack.Rental, Standing(), Loaded, inUse))
    assertEquals(ItemStanding.InUse, packStanding(Pack.Combo, Standing(), Loaded, inUse))
    assertEquals(ItemStanding.Included, packStanding(Pack.Vhs, Standing(), Loaded, inUse))
  }
}
