package com.pocketvcr.core.domain.membership

import com.pocketvcr.core.domain.store.AppUserId
import com.pocketvcr.core.domain.store.DisplayPrice
import com.pocketvcr.core.domain.store.Pack
import com.pocketvcr.core.domain.store.PurchaseResult
import com.pocketvcr.core.domain.store.StoreItem
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.datetime.LocalDate

class FakeMembershipRepository(
  initial: Standing = Standing(),
  override val storeOpen: Boolean = true,
  var prices: StorePrices? = StorePrices(),
  knownPrices: StorePrices? = null,
  var purchaseResult: PurchaseResult = PurchaseResult.Purchased,
  var restoreOutcome: RestoreOutcome = RestoreOutcome.NothingToRestore,
  override val stocked: Set<Pack> = Pack.entries.toSet(),
  override val appUserId: AppUserId? = null,
) : MembershipRepository {
  override val standing = MutableStateFlow(initial)
  override val knownPrices = MutableStateFlow(knownPrices)
  override val arrivals = MutableSharedFlow<StoreItem>(extraBufferCapacity = 1)

  /** Completed by a test to let a purchase that is in progress finish. Null finishes at once. */
  var purchaseGate: CompletableDeferred<Unit>? = null
  var priceRequests = 0
  val bought = mutableListOf<StoreItem>()
  var restores = 0

  /** What a restore that finds nothing does besides answering, such as ending a hold. */
  var onNothingToRestore: () -> Unit = {}

  /** What [storedStanding] reads, where it differs from the standing in hand before the stored one is read. */
  var stored: Standing? = null

  override suspend fun storedStanding(): Standing = stored ?: standing.value

  /** False until a test says the stored standing has been read. */
  val standingRead = MutableStateFlow(true)

  override val readStanding: Flow<Standing?> =
    combine(standing, standingRead) { standing, read -> standing.takeIf { read } }

  override suspend fun prices(): StorePrices? {
    priceRequests++
    return prices
  }

  override suspend fun buy(item: StoreItem): PurchaseResult {
    bought += item
    purchaseGate?.await()
    return purchaseResult.also { result ->
      when (result) {
        PurchaseResult.Purchased -> standing.update { it.with(item) }
        PurchaseResult.Pending -> standing.update { it.copy(holds = it.holds + item) }
        PurchaseResult.Cancelled, is PurchaseResult.Failed -> Unit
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

  /** An order on hold comes through with nobody waiting on [buy]. */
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
