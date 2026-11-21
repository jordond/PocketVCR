package com.pocketvcr.core.domain.config

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.domain.store.Pack
import com.pocketvcr.core.domain.store.PackKind
import com.pocketvcr.core.domain.store.StoreItem

private const val CategoryPrefix = "kind:"
private const val BundlePrefix = "bundle:"
private const val PackPrefix = "pack:"

/** What a promo is about, and what a tap on it opens. */
@Immutable
sealed interface StoreTarget {
  /** The target as the document writes it. */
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

  /** The store's page for one kind of pack. */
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
    /** Null for a target this release does not know, a pack name that is not a [Pack], or a pack that is not sold. */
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

private val PackKind.key: String get() = name.lowercase()

/** The item the target sells, or null for [StoreTarget.Store] and [StoreTarget.Category], which are places. */
val StoreTarget.item: StoreItem?
  get() =
    when (this) {
      StoreTarget.Store, is StoreTarget.Category -> null
      StoreTarget.Card -> StoreItem.Card
      StoreTarget.OwnTheStore -> StoreItem.OwnTheStore
      is StoreTarget.Bundle -> StoreItem.Bundle(kind)
      is StoreTarget.OfPack -> StoreItem.OfPack(pack)
    }
