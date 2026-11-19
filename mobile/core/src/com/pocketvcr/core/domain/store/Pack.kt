package com.pocketvcr.core.domain.store

import androidx.compose.runtime.Immutable
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** The kinds of pack the store sells, in the order it lists them. */
enum class PackKind {
  Decks,
  Formats,
  Sleeves,
  Sounds,
}

/**
 * Everything a pack can be, the included one of each kind first. A name is stored with what the
 * customer owns, so it is never changed. [product] is null for a pack that comes with the app.
 */
enum class Pack(
  val kind: PackKind,
  val product: ProductId?,
  /** False until the pack's content is built. The store lists and counts only what is available. */
  val available: Boolean = product == null,
) {
  Rental(PackKind.Decks, null),
  RecRoom(PackKind.Decks, ProductId("deck_rec_room"), available = true),
  Combo(PackKind.Decks, ProductId("deck_combo"), available = true),
  Camcorder(PackKind.Decks, ProductId("deck_camcorder"), available = true),
  EditBay(PackKind.Decks, ProductId("deck_edit_bay"), available = true),

  Vhs(PackKind.Formats, null),
  Betamax(PackKind.Formats, ProductId("format_betamax"), available = true),
  Hi8(PackKind.Formats, ProductId("format_hi8"), available = true),
  Cctv(PackKind.Formats, ProductId("format_cctv"), available = true),
  Broadcast(PackKind.Formats, ProductId("format_broadcast"), available = true),

  PlainSleeves(PackKind.Sleeves, null),
  HorrorSleeves(PackKind.Sleeves, ProductId("sleeves_horror"), available = true),
  ActionSleeves(PackKind.Sleeves, ProductId("sleeves_action"), available = true),
  WorkoutSleeves(PackKind.Sleeves, ProductId("sleeves_workout"), available = true),
  WeddingSleeves(PackKind.Sleeves, ProductId("sleeves_wedding"), available = true),

  RentalSounds(PackKind.Sounds, null),
  TopLoaderSounds(PackKind.Sounds, ProductId("sounds_top_loader"), available = true),
  ComboSounds(PackKind.Sounds, ProductId("sounds_combo"), available = true),
  CamcorderSounds(PackKind.Sounds, ProductId("sounds_camcorder"), available = true),
  EditBaySounds(PackKind.Sounds, ProductId("sounds_edit_bay"), available = true),
  ;

  val included: Boolean get() = product == null

  /** The deck pack that brings this sound pack with it, so a deck is heard as it is seen. */
  val deck: Pack?
    get() =
      when (this) {
        TopLoaderSounds -> RecRoom
        ComboSounds -> Combo
        CamcorderSounds -> Camcorder
        EditBaySounds -> EditBay
        else -> null
      }

  companion object {
    fun of(kind: PackKind): List<Pack> = entries.filter { it.kind == kind }

    /** Own the Store is only a deal once this many packs are listed, so it is not offered below it. */
    const val FewestForOwnTheStore = 4

    /** A kind's bundle is only a deal once this many of its packs are sold, so it is not offered below it. */
    const val FewestForBundle = 2
  }
}

/**
 * The packs the customer has bought. Own the Store stands for every pack, now and later
 *, and a kind's bundle for every pack of that kind, now and later.
 */
@Immutable
@Serializable
data class Ownership(
  val packs: Set<Pack> = emptySet(),
  val ownsTheStore: Boolean = false,
  val bundles: Set<PackKind> = emptySet(),
)

/** A sound pack is also owned with its deck. */
fun Ownership.owns(pack: Pack): Boolean =
  pack.included || ownsTheStore || pack in packs || pack.kind in bundles || pack.deck?.let(::owns) == true

/** Something the store sells: the card, Own the Store, or a pack that does not come with the app. */
@Immutable
@Serializable
sealed interface StoreItem {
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

  /** Every pack of one [kind], now and later. */
  @Serializable
  @SerialName("bundle")
  data class Bundle(
    val kind: PackKind,
  ) : StoreItem {
    override val product: ProductId get() = ProductId("bundle_${kind.name.lowercase()}")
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

/** The item that sells [this], or null for a pack that comes with the app. */
val Pack.item: StoreItem? get() = if (included) null else StoreItem.OfPack(this)
