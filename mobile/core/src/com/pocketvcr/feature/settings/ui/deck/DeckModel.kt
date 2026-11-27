package com.pocketvcr.feature.settings.ui.deck

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.analytics.Analytics
import com.pocketvcr.core.domain.analytics.AnalyticsEvent
import com.pocketvcr.core.domain.analytics.token
import com.pocketvcr.core.domain.membership.MembershipRepository
import com.pocketvcr.core.domain.membership.Standing
import com.pocketvcr.core.domain.membership.StorePrices
import com.pocketvcr.core.domain.settings.DeckStyle
import com.pocketvcr.core.domain.settings.SettingsRepository
import com.pocketvcr.core.domain.settings.SoundSet
import com.pocketvcr.core.domain.store.DisplayPrice
import com.pocketvcr.core.domain.store.Pack
import com.pocketvcr.core.domain.store.PackChoice
import com.pocketvcr.core.domain.store.packChoices
import com.pocketvcr.core.domain.store.selling
import com.pocketvcr.core.platform.sound.SoundEffects
import com.pocketvcr.core.platform.sound.SoundSample
import dev.stateholder.extensions.viewmodel.UiStateViewModel
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Chooses the deck every tape plays on (screens.md section 10i, D174). */
@Inject
@ContributesIntoMap(AppScope::class, binding<ViewModel>())
@ViewModelKey
internal class DeckModel(
  private val settings: SettingsRepository,
  membership: MembershipRepository,
  private val effects: SoundEffects,
  private val analytics: Analytics,
) : UiStateViewModel<DeckModel.State, DeckModel.Event>(
    State(
      deck = settings.settings.value.deckStyle,
      sounds = settings.settings.value.soundSet,
      standing = membership.standing.value,
      selling = membership.selling,
      prices = membership.knownPrices.value,
      canHear = effects.available,
    ),
  ) {
  private var hearing: Job? = null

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
    analytics.track(AnalyticsEvent.DeckStyleChanged(token(deck.name), owned = choice.usable))
    if (!choice.usable) {
      emit(Event.OpenPack(deck.pack))
      return
    }
    viewModelScope.launch { settings.update { it.copy(deckStyle = deck) } }
  }

  /** Null is "Match the deck". A set that is not owned is not put in use: its pack's page is where it is heard. */
  fun setSounds(set: SoundSet?) {
    val option = state.value.soundOptions.firstOrNull { it.set == set } ?: return
    analytics.track(AnalyticsEvent.SoundSetChanged(set?.let { token(it.name) } ?: MatchTheDeck, owned = option.usable))
    if (!option.usable) {
      emit(Event.OpenPack(checkNotNull(set).pack))
      return
    }
    viewModelScope.launch { settings.update { it.copy(soundSet = set) } }
  }

  /**
   * Plays a short run of [option]'s sounds, or stops it when it is the line playing. A set that is
   * not owned is heard too, without being chosen, and "Match the deck" plays what the deck would.
   * One plays at a time. The Deck sounds switch does not silence it, since it was asked for.
   */
  fun hear(option: SoundOption) {
    val wasHearing = state.value.isHearing(option)
    stopHearing()
    if (wasHearing) return
    val set =
      option.set ?: settings.settings.value
        .copy(soundSet = null)
        .sounds(state.value.standing::owns)
    updateState { it.copy(hearing = option) }
    val job =
      viewModelScope.launch(start = CoroutineStart.LAZY) {
        effects.hear(set, HeardSamples)
      }
    job.invokeOnCompletion {
      if (hearing === job) {
        hearing = null
        updateState { it.copy(hearing = null) }
      }
    }
    hearing = job
    job.start()
  }

  /** Stops what [hear] is playing, as when the screen is left. */
  fun stopHearing() {
    val job = hearing ?: return
    hearing = null
    job.cancel()
    updateState { it.copy(hearing = null) }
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
    /** False where nothing can sound, so no line offers to be heard. */
    val canHear: Boolean = true,
    /** The line being heard, or null when none is. */
    val hearing: SoundOption? = null,
  ) {
    fun isHearing(option: SoundOption): Boolean = hearing != null && hearing.set == option.set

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

  private companion object {
    /** The cassette going in, then the deck loading it and playing: about two to three seconds. */
    val HeardSamples = listOf(SoundSample.TapeIn, SoundSample.Play)
  }

  internal sealed interface Event {
    data class OpenPack(
      val pack: Pack,
    ) : Event
  }
}

/** "Match the deck", as a usage count names the choice of no set. */
private const val MatchTheDeck = "match_deck"
