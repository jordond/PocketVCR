package com.pocketvcr.core.model.membership

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.model.store.Ownership
import com.pocketvcr.core.model.store.Pack
import com.pocketvcr.core.model.store.StoreItem
import com.pocketvcr.core.model.store.owns
import kotlinx.datetime.LocalDate
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Immutable
@Serializable
internal data class Standing(
  // Stored under the name it had when the card was the only thing sold.
  @SerialName("isMember") val hasCard: Boolean = false,
  // The day the card or the store was bought. It outlives a refund, which costs nothing.
  val memberSince: LocalDate? = null,
  val ownership: Ownership = Ownership(),
  val holds: Set<StoreItem> = emptySet(),
) {
  /**
   * The one check every gate makes. Own the Store includes the card.
   */
  val isMember: Boolean get() = hasCard || ownership.ownsTheStore

  val pending: Boolean get() = StoreItem.Card in holds

  val items: Set<StoreItem>
    get() =
      buildSet {
        if (hasCard) add(StoreItem.Card)
        addAll(ownership.items)
      }

  /**
   * Gives a members' pack to whoever has the card, Own the Store included, and to no one else.
   */
  fun owns(pack: Pack): Boolean = if (pack.members) isMember else ownership.owns(pack)

  fun has(item: StoreItem): Boolean =
    when (item) {
      StoreItem.Card -> isMember
      StoreItem.OwnTheStore -> ownership.ownsTheStore
      is StoreItem.Bundle -> ownership.ownsTheStore || item.kind in ownership.bundles
      is StoreItem.OfPack -> owns(item.pack)
    }
}
