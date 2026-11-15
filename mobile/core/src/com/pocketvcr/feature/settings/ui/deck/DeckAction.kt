package com.pocketvcr.feature.settings.ui.deck

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.domain.settings.DeckStyle
import com.pocketvcr.core.domain.settings.SoundSet

@Immutable
internal sealed interface DeckAction {
  data object Back : DeckAction

  data class SetDeck(
    val deck: DeckStyle,
  ) : DeckAction

  /** Null is "Match the deck". */
  data class SetSounds(
    val set: SoundSet?,
  ) : DeckAction
}
