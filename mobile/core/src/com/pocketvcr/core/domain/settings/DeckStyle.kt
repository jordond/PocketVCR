package com.pocketvcr.core.domain.settings

import com.pocketvcr.core.domain.store.Pack
import kotlinx.serialization.Serializable

/**
 * The television, deck and remote every tape plays on. The names are stored with the
 * settings, so they are permanent.
 */
@Serializable
enum class DeckStyle(
  /** The pack the deck comes in. */
  val pack: Pack,
) {
  Rental(Pack.Rental),
  RecRoom(Pack.RecRoom),
  Combo(Pack.Combo),
  Camcorder(Pack.Camcorder),
  EditBay(Pack.EditBay),
}
