package com.pocketvcr.core.model.store

/**
 * Lists the included pack of each kind first. A name is stored with what the customer owns, so never change
 * one. [product] is null for a pack that comes with the app.
 */
internal enum class Pack(
  val kind: PackKind,
  val product: ProductId?,
  // False until the pack's content is built. The store lists and counts only what is available.
  val available: Boolean = true,
  // The deck pack that brings this sound pack with it, so a deck is heard as it is seen.
  val deck: Pack? = null,
) {
  Rental(PackKind.Decks, null),
  RecRoom(PackKind.Decks, ProductId("deck_rec_room")),
  Combo(PackKind.Decks, ProductId("deck_combo")),
  Camcorder(PackKind.Decks, ProductId("deck_camcorder")),
  EditBay(PackKind.Decks, ProductId("deck_edit_bay")),

  Vhs(PackKind.Formats, null),
  Betamax(PackKind.Formats, ProductId("format_betamax")),
  Hi8(PackKind.Formats, ProductId("format_hi8")),
  Cctv(PackKind.Formats, ProductId("format_cctv")),
  Broadcast(PackKind.Formats, ProductId("format_broadcast")),

  PlainSleeves(PackKind.Sleeves, null),
  HorrorSleeves(PackKind.Sleeves, ProductId("sleeves_horror")),
  ActionSleeves(PackKind.Sleeves, ProductId("sleeves_action")),
  WorkoutSleeves(PackKind.Sleeves, ProductId("sleeves_workout")),
  WeddingSleeves(PackKind.Sleeves, ProductId("sleeves_wedding")),

  RentalSounds(PackKind.Sounds, null),
  TopLoaderSounds(PackKind.Sounds, ProductId("sounds_top_loader"), deck = RecRoom),
  ComboSounds(PackKind.Sounds, ProductId("sounds_combo"), deck = Combo),
  CamcorderSounds(PackKind.Sounds, ProductId("sounds_camcorder"), deck = Camcorder),
  EditBaySounds(PackKind.Sounds, ProductId("sounds_edit_bay"), deck = EditBay),
  ;

  val included: Boolean get() = product == null

  companion object {
    fun of(kind: PackKind): List<Pack> = entries.filter { it.kind == kind }

    // Own the Store is only a deal once this many packs are listed, so it is not offered below it.
    const val FewestForOwnTheStore = 4

    // A kind's bundle is only a deal once this many of its packs are sold, so it is not offered below it.
    const val FewestForBundle = 2
  }
}
