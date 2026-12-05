package com.pocketvcr.core.model.store

import com.pocketvcr.core.model.store.PackSource.Included
import com.pocketvcr.core.model.store.PackSource.Members
import com.pocketvcr.core.model.store.PackSource.Sold

/**
 * Lists the included pack of each kind first, then the sold ones, then the members' ones. A name is stored with
 * what the customer owns, so never change one.
 */
internal enum class Pack(
  val kind: PackKind,
  val source: PackSource,
  // False until the pack's content is built. The store lists and counts only what is available.
  val available: Boolean = true,
  // Deck pack that includes this sound pack, so a deck sounds the way it looks.
  val deck: Pack? = null,
) {
  Rental(PackKind.Decks, Included),
  RecRoom(PackKind.Decks, Sold(ProductId("deck_rec_room"))),
  Combo(PackKind.Decks, Sold(ProductId("deck_combo"))),
  Camcorder(PackKind.Decks, Sold(ProductId("deck_camcorder"))),
  EditBay(PackKind.Decks, Sold(ProductId("deck_edit_bay"))),
  MembersDeck(PackKind.Decks, Members, available = false),

  Vhs(PackKind.Formats, Included),
  Betamax(PackKind.Formats, Sold(ProductId("format_betamax"))),
  Hi8(PackKind.Formats, Sold(ProductId("format_hi8"))),
  Cctv(PackKind.Formats, Sold(ProductId("format_cctv"))),
  Broadcast(PackKind.Formats, Sold(ProductId("format_broadcast"))),

  PlainSleeves(PackKind.Sleeves, Included),
  HorrorSleeves(PackKind.Sleeves, Sold(ProductId("sleeves_horror"))),
  ActionSleeves(PackKind.Sleeves, Sold(ProductId("sleeves_action"))),
  WorkoutSleeves(PackKind.Sleeves, Sold(ProductId("sleeves_workout"))),
  WeddingSleeves(PackKind.Sleeves, Sold(ProductId("sleeves_wedding"))),
  MembersCase(PackKind.Sleeves, Members, available = false),

  RentalSounds(PackKind.Sounds, Included),
  TopLoaderSounds(PackKind.Sounds, Sold(ProductId("sounds_top_loader")), deck = RecRoom),
  ComboSounds(PackKind.Sounds, Sold(ProductId("sounds_combo")), deck = Combo),
  CamcorderSounds(PackKind.Sounds, Sold(ProductId("sounds_camcorder")), deck = Camcorder),
  EditBaySounds(PackKind.Sounds, Sold(ProductId("sounds_edit_bay")), deck = EditBay),
  ;

  val included: Boolean get() = source == Included

  // True only for a pack with a product of its own. Everything that offers, prices or counts packs reads this.
  val sold: Boolean get() = source is Sold

  // Comes with the card, and is in no aisle, bundle or count.
  val members: Boolean get() = source == Members

  val product: ProductId? get() = (source as? Sold)?.product

  companion object {
    fun of(kind: PackKind): List<Pack> = entries.filter { it.kind == kind }

    // Own the Store is only a deal once this many packs are listed, so it is not offered below it.
    const val FewestForOwnTheStore = 4

    // A kind's bundle is only a deal once this many of its packs are sold, so it is not offered below it.
    const val FewestForBundle = 2
  }
}

/**
 * Says how a customer comes to have a pack: with the app, by buying it, or with the card.
 */
internal sealed interface PackSource {
  data object Included : PackSource

  data class Sold(
    val product: ProductId,
  ) : PackSource

  data object Members : PackSource
}
