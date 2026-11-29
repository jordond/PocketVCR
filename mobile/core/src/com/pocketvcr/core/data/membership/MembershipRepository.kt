package com.pocketvcr.core.data.membership

import com.pocketvcr.core.model.membership.RestoreOutcome
import com.pocketvcr.core.model.membership.Standing
import com.pocketvcr.core.model.store.AppUserId
import com.pocketvcr.core.model.store.BillingPurchaseOutcome
import com.pocketvcr.core.model.store.Pack
import com.pocketvcr.core.model.store.StoreItem
import com.pocketvcr.core.model.store.StorePrices
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

internal interface MembershipRepository {
  /**
   * Starts following the store's entitlements and asks it for the prices. Only the first call in a
   * run of the app has an effect.
   */
  fun start()

  /**
   * Gives false where nothing can be bought, which is desktop and web.
   */
  val storeOpen: Boolean

  /**
   * Gives the customer's ID at RevenueCat, which support asks for, or null where nothing can be bought.
   */
  val appUserId: AppUserId?

  /**
   * Gives the packs the store lists: the included ones, and the sold ones whose content is built.
   */
  val stocked: Set<Pack>

  /**
   * Gives a guest's standing until the stored one has been read.
   */
  val standing: StateFlow<Standing>

  /**
   * Waits for the stored standing, for work that must not take a guest's for it.
   */
  suspend fun storedStanding(): Standing

  /**
   * Gives null until the stored standing has been read, for what must not draw a guest's for a frame.
   */
  val readStanding: Flow<Standing?>

  /**
   * Gives an order that was on hold and came through with nobody waiting on [buy] to hear of it. Not
   * replayed, so a collector that starts later does not hear of an earlier one.
   */
  val arrivals: Flow<StoreItem>

  /**
   * Holds the prices the store last gave, so a screen opens with them while [prices] asks again, and
   * what shows a price outside the store follows them. Null until the store has answered once.
   */
  val knownPrices: StateFlow<StorePrices?>

  /**
   * Asks the store again. Gives [knownPrices]' value when it does not answer, so null only when it
   * never has.
   */
  suspend fun prices(): StorePrices?

  suspend fun buy(item: StoreItem): BillingPurchaseOutcome

  suspend fun restore(): RestoreOutcome
}
