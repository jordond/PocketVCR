package com.pocketvcr.core.domain.settings

import com.pocketvcr.core.domain.store.Pack
import kotlinx.serialization.Serializable

/**
 * The sounds a deck makes. They go with any deck. The names are stored with the settings,
 * so they are permanent.
 */
@Serializable
enum class SoundSet(
  /** The pack the sounds come in. */
  val pack: Pack,
) {
  Rental(Pack.RentalSounds),
  TopLoader(Pack.TopLoaderSounds),
  Combo(Pack.ComboSounds),
  Camcorder(Pack.CamcorderSounds),
  EditBay(Pack.EditBaySounds),
}

/** The sounds that are a deck's own, which "Match the deck" plays where their pack is owned. */
val DeckStyle.sounds: SoundSet
  get() =
    when (this) {
      DeckStyle.Rental -> SoundSet.Rental
      DeckStyle.RecRoom -> SoundSet.TopLoader
      DeckStyle.Combo -> SoundSet.Combo
      DeckStyle.Camcorder -> SoundSet.Camcorder
      DeckStyle.EditBay -> SoundSet.EditBay
    }
