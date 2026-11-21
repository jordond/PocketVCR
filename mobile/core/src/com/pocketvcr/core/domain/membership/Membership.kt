package com.pocketvcr.core.domain.membership

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.domain.store.AppUserId
import com.pocketvcr.core.domain.store.BillingFailure
import com.pocketvcr.core.domain.store.DisplayPrice
import com.pocketvcr.core.domain.store.Ownership
import com.pocketvcr.core.domain.store.Pack
import com.pocketvcr.core.domain.store.PurchaseResult
import com.pocketvcr.core.domain.store.StoreItem
import com.pocketvcr.core.domain.store.owns
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.datetime.LocalDate
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** What the customer has bought, as this device remembers it. */
@Immutable
@Serializable
data class Standing(
  // Stored under the name it had when the card was the only thing sold.
  @SerialName("isMember") val hasCard: Boolean = false,
  /** The day the card or the store was bought. It outlives a refund, which costs nothing. */
  val memberSince: LocalDate? = null,
  val ownership: Ownership = Ownership(),
  /** What the store took an order for and has not been paid for yet. */
  val holds: Set<StoreItem> = emptySet(),
) {
  /** The one check every gate makes. Own the Store includes the card. */
  val isMember: Boolean get() = hasCard || ownership.ownsTheStore

  /** The store took an order for the card and has not been paid yet. */
  val pending: Boolean get() = StoreItem.Card in holds

  /** What was bought, item by item. Own the Store is one item, not the card and the packs it stands for. */
  val items: Set<StoreItem>
    get() =
      buildSet {
        if (hasCard) add(StoreItem.Card)
        if (ownership.ownsTheStore) add(StoreItem.OwnTheStore)
        ownership.bundles.forEach { add(StoreItem.Bundle(it)) }
        ownership.packs.filterNot { it.included }.forEach { add(StoreItem.OfPack(it)) }
      }

  fun owns(pack: Pack): Boolean = ownership.owns(pack)

  /** Whether the customer has [item] already, so that it is not sold to them again. */
  fun has(item: StoreItem): Boolean =
    when (item) {
      StoreItem.Card -> isMember
      StoreItem.OwnTheStore -> ownership.ownsTheStore
      is StoreItem.Bundle -> ownership.ownsTheStore || item.kind in ownership.bundles
      is StoreItem.OfPack -> owns(item.pack)
    }
}

/** What is on sale and for how much. An item the store does not offer has no price. */
@Immutable
data class StorePrices(
  private val byItem: Map<StoreItem, DisplayPrice> = emptyMap(),
) {
  operator fun get(item: StoreItem): DisplayPrice? = byItem[item]
}

sealed interface RestoreOutcome {
  /** [items] is everything this account holds, which is never empty. */
  data class Restored(
    val items: Set<StoreItem>,
  ) : RestoreOutcome

  /** The store answered, and this account has bought nothing. */
  data object NothingToRestore : RestoreOutcome

  data class Failed(
    val failure: BillingFailure,
  ) : RestoreOutcome
}

/** The store's repository: the card, Own the Store and the packs. */
interface MembershipRepository {
  /** False where nothing can be bought, which is desktop and web. */
  val storeOpen: Boolean

  /** The customer's ID at RevenueCat, which support asks for. Null where nothing can be bought. */
  val appUserId: AppUserId?

  /** The packs the store lists: the included ones, and the sold ones whose content is built. */
  val stocked: Set<Pack>

  /** The standing now. It is a guest's until the stored one has been read. */
  val standing: StateFlow<Standing>

  /** The standing once the stored one has been read, for work that must not take a guest's for it. */
  suspend fun storedStanding(): Standing

  /** Null until the stored standing has been read, then the standing, for what must not draw a guest's for a frame. */
  val readStanding: Flow<Standing?>

  /**
   * An order that was on hold came through, with nobody waiting on [buy] to hear of it. It is
   * not replayed, so a collector that starts later does not hear of an earlier one.
   */
  val arrivals: Flow<StoreItem>

  /**
   * The prices the store last gave, held so that a screen opens with them while [prices] asks
   * again, and followed by what shows a price outside the store. Null until the store has
   * answered once, and new each time [prices] has an answer.
   */
  val knownPrices: StateFlow<StorePrices?>

  /** Asks the store again. When it does not answer this is [knownPrices]' value, so null only when it never has. */
  suspend fun prices(): StorePrices?

  suspend fun buy(item: StoreItem): PurchaseResult

  suspend fun restore(): RestoreOutcome
}
