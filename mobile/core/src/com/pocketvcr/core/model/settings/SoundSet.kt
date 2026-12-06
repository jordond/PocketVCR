package com.pocketvcr.core.model.settings

import com.pocketvcr.core.model.store.Pack
import kotlinx.serialization.Serializable

/**
 * A set goes with any deck. A name is stored with the settings: never change one.
 */
@Serializable
internal enum class SoundSet(
  val pack: Pack,
) {
  Rental(Pack.RentalSounds),
  TopLoader(Pack.TopLoaderSounds),
  Combo(Pack.ComboSounds),
  Camcorder(Pack.CamcorderSounds),
  EditBay(Pack.EditBaySounds),
}

/**
 * Gives the deck's own sounds, which "Match the deck" plays where their pack is owned.
 */
internal val DeckStyle.sounds: SoundSet
  get() =
    when (this) {
      DeckStyle.Rental -> SoundSet.Rental
      DeckStyle.RecRoom -> SoundSet.TopLoader
      DeckStyle.Combo -> SoundSet.Combo
      DeckStyle.Camcorder -> SoundSet.Camcorder
      DeckStyle.EditBay -> SoundSet.EditBay
      DeckStyle.GoldCard -> SoundSet.Rental
    }
