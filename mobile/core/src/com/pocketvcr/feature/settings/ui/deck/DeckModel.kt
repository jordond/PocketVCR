package com.pocketvcr.feature.settings.ui.deck

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.membership.MembershipRepository
import com.pocketvcr.core.domain.membership.Standing
import com.pocketvcr.core.domain.membership.StorePrices
import com.pocketvcr.core.domain.settings.DeckStyle
import com.pocketvcr.core.domain.settings.SettingsRepository
import com.pocketvcr.core.domain.settings.SoundSet
import com.pocketvcr.core.domain.store.Pack
import com.pocketvcr.core.domain.store.PackChoice
import com.pocketvcr.core.domain.store.packChoices
import com.pocketvcr.core.domain.store.selling
import com.pocketvcr.core.platform.billing.DisplayPrice
import dev.stateholder.extensions.viewmodel.UiStateViewModel
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.launch

/** Chooses the deck every tape plays on (screens.md section 10i, D174). */
@Inject
@ContributesIntoMap(AppScope::class, binding<ViewModel>())
@ViewModelKey
internal class DeckModel(
  private val settings: SettingsRepository,
  membership: MembershipRepository,
) : UiStateViewModel<DeckModel.State, DeckModel.Event>(
    State(
      deck = settings.settings.value.deckStyle,
      sounds = settings.settings.value.soundSet,
      standing = membership.standing.value,
      selling = membership.selling,
    ),
  ) {
  init {
    settings.settings.mergeState { state, stored -> state.copy(deck = stored.deckStyle, sounds = stored.soundSet) }
    membership.standing.mergeState { state, standing -> state.copy(standing = standing) }
    if (membership.storeOpen) {
      viewModelScope.launch {
        val prices = membership.prices()
        updateState { it.copy(prices = prices) }
      }
    }
  }

  /** A deck that is not owned is not put in use: its pack's page is where it is seen. */
  fun setDeck(deck: DeckStyle) {
    val choice = state.value.decks.firstOrNull { it.value == deck } ?: return
    if (!choice.usable) {
      emit(Event.OpenPack(deck.pack))
      return
    }
    viewModelScope.launch { settings.update { it.copy(deckStyle = deck) } }
  }

  /** Null is "Match the deck". A set that is not owned is not put in use: its pack's page is where it is heard. */
  fun setSounds(set: SoundSet?) {
    val option = state.value.soundOptions.firstOrNull { it.set == set } ?: return
    if (!option.usable) {
      emit(Event.OpenPack(checkNotNull(set).pack))
      return
    }
    viewModelScope.launch { settings.update { it.copy(soundSet = set) } }
  }

  /** One line of the sounds list: a set, or "Match the deck" when [set] is null. */
  @Immutable
  internal data class SoundOption(
    val set: SoundSet?,
    val usable: Boolean = true,
    val price: DisplayPrice? = null,
  )

  @Immutable
  internal data class State(
    val deck: DeckStyle,
    /** The sounds that were chosen, or null to match the deck. */
    val sounds: SoundSet?,
    val standing: Standing,
    val selling: Set<Pack> = emptySet(),
    val prices: StorePrices? = null,
  ) {
    /** The decks to pick from. The one in use stays usable after a refund, until another is picked. */
    val decks: List<PackChoice<DeckStyle>> =
      packChoices(DeckStyle.entries, DeckStyle::pack, deck, standing, selling, prices)

    /** "Match the deck" first, then the sets as the decks are listed. */
    val soundOptions: List<SoundOption> =
      listOf(SoundOption(set = null)) +
        packChoices(SoundSet.entries, SoundSet::pack, sounds, standing, selling, prices)
          .map { SoundOption(it.value, it.usable, it.price) }

    val soundOption: SoundOption?
      get() = soundOptions.firstOrNull { it.set == sounds }
  }

  internal sealed interface Event {
    data class OpenPack(
      val pack: Pack,
    ) : Event
  }
}
