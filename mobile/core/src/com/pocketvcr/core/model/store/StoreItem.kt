package com.pocketvcr.core.model.store

import androidx.compose.runtime.Immutable
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Immutable
@Serializable
internal sealed interface StoreItem {
  val product: ProductId

  @Serializable
  @SerialName("card")
  data object Card : StoreItem {
    override val product: ProductId get() = ProductId("membership_card")
  }

  @Serializable
  @SerialName("own_the_store")
  data object OwnTheStore : StoreItem {
    override val product: ProductId get() = ProductId("own_the_store")
  }

  /**
   * Every pack of one [kind], now and later.
   */
  @Serializable
  @SerialName("bundle")
  data class Bundle(
    val kind: PackKind,
  ) : StoreItem {
    override val product: ProductId get() = ProductId("bundle_${kind.key}")
  }

  @Serializable
  @SerialName("pack")
  data class OfPack(
    val pack: Pack,
  ) : StoreItem {
    init {
      require(!pack.included) { "$pack comes with the app and is not sold" }
    }

    override val product: ProductId get() = checkNotNull(pack.product)
  }

  companion object {
    val all: List<StoreItem> =
      listOf<StoreItem>(Card, OwnTheStore) + PackKind.entries.map(::Bundle) +
        Pack.entries.filterNot { it.included }.map(::OfPack)
  }
}

internal val Pack.item: StoreItem? get() = if (included) null else StoreItem.OfPack(this)
