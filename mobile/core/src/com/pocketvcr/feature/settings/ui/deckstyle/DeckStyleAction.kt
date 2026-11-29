package com.pocketvcr.feature.settings.ui.deckstyle

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.model.settings.DeckStyle
import com.pocketvcr.core.model.settings.SoundSet

@Immutable
internal sealed interface DeckStyleAction {
  data object Back : DeckStyleAction

  data class SetDeck(
    val deck: DeckStyle,
  ) : DeckStyleAction

  data class SetSounds(
    val set: SoundSet?,
  ) : DeckStyleAction

  data class Hear(
    val option: DeckStyleModel.SoundOption,
  ) : DeckStyleAction
}
