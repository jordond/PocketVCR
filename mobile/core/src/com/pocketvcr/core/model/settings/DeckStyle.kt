package com.pocketvcr.core.model.settings

import com.pocketvcr.core.model.store.Pack
import kotlinx.serialization.Serializable

/**
 * A name is stored with the settings: never change one.
 */
@Serializable
internal enum class DeckStyle(
  val pack: Pack,
) {
  Rental(Pack.Rental),
  RecRoom(Pack.RecRoom),
  Combo(Pack.Combo),
  Camcorder(Pack.Camcorder),
  EditBay(Pack.EditBay),
  GoldCard(Pack.MembersDeck),
}
