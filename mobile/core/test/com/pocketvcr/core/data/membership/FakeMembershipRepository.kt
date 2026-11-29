package com.pocketvcr.core.data.membership

import com.pocketvcr.core.model.membership.RestoreOutcome
import com.pocketvcr.core.model.membership.Standing
import com.pocketvcr.core.model.store.AppUserId
import com.pocketvcr.core.model.store.BillingPurchaseOutcome
import com.pocketvcr.core.model.store.DisplayPrice
import com.pocketvcr.core.model.store.Pack
import com.pocketvcr.core.model.store.StoreItem
import com.pocketvcr.core.model.store.StorePrices
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.datetime.LocalDate

internal class FakeMembershipRepository(
  initial: Standing = Standing(),
  override val storeOpen: Boolean = true,
  var prices: StorePrices? = StorePrices(),
  knownPrices: StorePrices? = null,
  var purchaseOutcome: BillingPurchaseOutcome = BillingPurchaseOutcome.Purchased,
  var restoreOutcome: RestoreOutcome = RestoreOutcome.NothingToRestore,
  override val stocked: Set<Pack> = Pack.entries.toSet(),
  override val appUserId: AppUserId? = null,
) : MembershipRepository {
  override val standing = MutableStateFlow(initial)
  override val knownPrices = MutableStateFlow(knownPrices)
  override val arrivals = MutableSharedFlow<StoreItem>(extraBufferCapacity = 1)

  var starts = 0

  override fun start() {
    starts++
  }

  /**
   * Holds a purchase in progress until a test completes it. Null finishes at once.
   */
  var purchaseGate: CompletableDeferred<Unit>? = null
  var priceRequests = 0
  val bought = mutableListOf<StoreItem>()
  var restores = 0

  var onNothingToRestore: () -> Unit = {}

  /**
   * Gives [storedStanding] its own answer, which differs from the standing in hand as it does before
   * the stored one is read.
   */
  var stored: Standing? = null

  override suspend fun storedStanding(): Standing = stored ?: standing.value

  val standingRead = MutableStateFlow(true)

  override val readStanding: Flow<Standing?> =
    combine(standing, standingRead) { standing, read -> standing.takeIf { read } }

  override suspend fun prices(): StorePrices? {
    priceRequests++
    return prices
  }

  override suspend fun buy(item: StoreItem): BillingPurchaseOutcome {
    bought += item
    purchaseGate?.await()
    return purchaseOutcome.also { result ->
      when (result) {
        BillingPurchaseOutcome.Purchased -> standing.update { it.with(item) }
        BillingPurchaseOutcome.Pending -> standing.update { it.copy(holds = it.holds + item) }
        BillingPurchaseOutcome.Cancelled, is BillingPurchaseOutcome.Failed -> Unit
      }
    }
  }

  override suspend fun restore(): RestoreOutcome {
    restores++
    return restoreOutcome.also { outcome ->
      if (outcome is RestoreOutcome.Restored) standing.update { outcome.items.fold(it) { s, item -> s.with(item) } }
      if (outcome == RestoreOutcome.NothingToRestore) onNothingToRestore()
    }
  }

  fun arrive(item: StoreItem = StoreItem.Card) {
    standing.update { it.with(item) }
    arrivals.tryEmit(item)
  }

  companion object {
    val JoinDate = LocalDate(2026, 11, 14)
    val CardRestored = RestoreOutcome.Restored(setOf(StoreItem.Card))

    fun pricesOf(vararg prices: Pair<StoreItem, DisplayPrice>) = StorePrices(prices.toMap())

    fun cardAt(price: DisplayPrice) = pricesOf(StoreItem.Card to price)
  }
}

private fun Standing.with(item: StoreItem): Standing {
  val held = copy(holds = holds - item)
  return when (item) {
    StoreItem.Card -> {
      held.copy(hasCard = true, memberSince = FakeMembershipRepository.JoinDate)
    }
    StoreItem.OwnTheStore -> {
      held.copy(memberSince = FakeMembershipRepository.JoinDate, ownership = ownership.copy(ownsTheStore = true))
    }
    is StoreItem.Bundle -> {
      held.copy(ownership = ownership.copy(bundles = ownership.bundles + item.kind))
    }
    is StoreItem.OfPack -> {
      held.copy(ownership = ownership.copy(packs = ownership.packs + item.pack))
    }
  }
}
