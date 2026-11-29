package com.pocketvcr.core.model.config

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.model.store.Pack
import com.pocketvcr.core.model.store.PackKind
import com.pocketvcr.core.model.store.StoreItem

private const val CategoryPrefix = "kind:"
private const val BundlePrefix = "bundle:"
private const val PackPrefix = "pack:"

@Immutable
internal sealed interface StoreTarget {
  val text: String

  data object Store : StoreTarget {
    override val text: String get() = "store"
  }

  data object Card : StoreTarget {
    override val text: String get() = "card"
  }

  data object OwnTheStore : StoreTarget {
    override val text: String get() = "own_the_store"
  }

  data class Category(
    val kind: PackKind,
  ) : StoreTarget {
    override val text: String get() = CategoryPrefix + kind.key
  }

  data class Bundle(
    val kind: PackKind,
  ) : StoreTarget {
    override val text: String get() = BundlePrefix + kind.key
  }

  data class OfPack(
    val pack: Pack,
  ) : StoreTarget {
    init {
      require(!pack.included) { "$pack comes with the app and is not sold" }
    }

    override val text: String get() = PackPrefix + pack.name
  }

  companion object {
    fun of(item: StoreItem): StoreTarget =
      when (item) {
        StoreItem.Card -> Card
        StoreItem.OwnTheStore -> OwnTheStore
        is StoreItem.Bundle -> Bundle(item.kind)
        is StoreItem.OfPack -> OfPack(item.pack)
      }

    /**
     * Gives null for a target this release does not know, a pack name that is not a [Pack], or a pack that is
     * not sold.
     */
    fun parse(text: String): StoreTarget? =
      when {
        text == Store.text -> Store
        text == Card.text -> Card
        text == OwnTheStore.text -> OwnTheStore
        text.startsWith(CategoryPrefix) -> kindOf(text.removePrefix(CategoryPrefix))?.let(::Category)
        text.startsWith(BundlePrefix) -> kindOf(text.removePrefix(BundlePrefix))?.let(::Bundle)
        text.startsWith(PackPrefix) -> packOf(text.removePrefix(PackPrefix))?.let(::OfPack)
        else -> null
      }

    private fun kindOf(key: String): PackKind? = PackKind.entries.firstOrNull { it.key == key }

    private fun packOf(name: String): Pack? = Pack.entries.firstOrNull { it.name == name && !it.included }
  }
}

/**
 * Gives null for [StoreTarget.Store] and [StoreTarget.Category], which are places.
 */
internal val StoreTarget.item: StoreItem?
  get() =
    when (this) {
      StoreTarget.Store, is StoreTarget.Category -> null
      StoreTarget.Card -> StoreItem.Card
      StoreTarget.OwnTheStore -> StoreItem.OwnTheStore
      is StoreTarget.Bundle -> StoreItem.Bundle(kind)
      is StoreTarget.OfPack -> StoreItem.OfPack(pack)
    }
