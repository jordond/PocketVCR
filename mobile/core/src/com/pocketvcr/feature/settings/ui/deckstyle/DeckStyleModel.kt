package com.pocketvcr.feature.settings.ui.deckstyle

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pocketvcr.core.data.analytics.Analytics
import com.pocketvcr.core.data.membership.MembershipRepository
import com.pocketvcr.core.data.settings.SettingsRepository
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.membership.GateRequests
import com.pocketvcr.core.domain.store.loadPrices
import com.pocketvcr.core.domain.store.selling
import com.pocketvcr.core.model.analytics.AnalyticsEvent
import com.pocketvcr.core.model.analytics.token
import com.pocketvcr.core.model.membership.Gate
import com.pocketvcr.core.model.membership.Standing
import com.pocketvcr.core.model.settings.DeckStyle
import com.pocketvcr.core.model.settings.SoundSet
import com.pocketvcr.core.model.store.DisplayPrice
import com.pocketvcr.core.model.store.Pack
import com.pocketvcr.core.model.store.PackChoice
import com.pocketvcr.core.model.store.StorePrices
import com.pocketvcr.core.model.store.packChoices
import com.pocketvcr.core.platform.sound.SoundDemo
import com.pocketvcr.core.platform.sound.SoundEffects
import dev.stateholder.extensions.viewmodel.UiStateViewModel
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

@Inject
@ContributesIntoMap(AppScope::class, binding<ViewModel>())
@ViewModelKey
internal class DeckStyleModel(
  private val settings: SettingsRepository,
  membership: MembershipRepository,
  private val effects: SoundEffects,
  private val analytics: Analytics,
  private val gates: GateRequests,
) : UiStateViewModel<DeckStyleModel.State, DeckStyleModel.Event>(
    State(
      deck = settings.settings.value.deckStyle,
      sounds = settings.settings.value.soundSet,
      standing = membership.standing.value,
      selling = membership.selling,
      storeOpen = membership.storeOpen,
      prices = membership.knownPrices.value,
      canHear = effects.available,
    ),
  ) {
  private var hearing: Job? = null

  init {
    settings.settings.mergeState { state, stored -> state.copy(deck = stored.deckStyle, sounds = stored.soundSet) }
    membership.standing.mergeState { state, standing -> state.copy(standing = standing) }
    if (membership.storeOpen) {
      membership
        .loadPrices()
        .onEach { prices -> updateState { it.copy(prices = prices.shown) } }
        .launchIn(viewModelScope)
    }
  }

  /**
   * A deck that is not owned is not put in use: its pack's page is where it is seen, or the members' gate for
   * a members' deck.
   */
  fun setDeck(deck: DeckStyle) {
    val choice = state.value.decks.firstOrNull { it.value == deck } ?: return
    analytics.track(AnalyticsEvent.DeckStyleChanged(token(deck.name), owned = choice.usable))
    when {
      choice.membersOnly -> return gates.request(Gate.MembersPack)
      !choice.usable -> return emit(Event.OpenPack(deck.pack))
    }
    viewModelScope.launch { settings.update { it.copy(deckStyle = deck) } }
  }

  /**
   * Null is "Match the deck". A set that is not owned is not put in use: its pack's page is where it is heard.
   */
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
   * Plays a short run of [option]'s sounds, or stops it when it is the line playing. A set that is not
   * owned is heard too, without being chosen. One plays at a time, and the Deck sounds switch does not
   * silence it, since it was asked for.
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

  fun stopHearing() {
    val job = hearing ?: return
    hearing = null
    job.cancel()
    updateState { it.copy(hearing = null) }
  }

  @Immutable
  internal data class SoundOption(
    val set: SoundSet?,
    val usable: Boolean = true,
    val price: DisplayPrice? = null,
  )

  @Immutable
  internal data class State(
    val deck: DeckStyle,
    /**
     * Null to match the deck.
     */
    val sounds: SoundSet?,
    val standing: Standing,
    val selling: Set<Pack> = emptySet(),
    val storeOpen: Boolean = false,
    val prices: StorePrices? = null,
    /**
     * False where nothing can sound, so no line offers to be heard.
     */
    val canHear: Boolean = true,
    val hearing: SoundOption? = null,
  ) {
    fun isHearing(option: SoundOption): Boolean = hearing != null && hearing.set == option.set

    /**
     * The one in use stays usable after a refund, until another is picked.
     */
    val decks: List<PackChoice<DeckStyle>> =
      packChoices(DeckStyle.entries, DeckStyle::pack, deck, standing, storeOpen, selling, prices)

    val soundOptions: List<SoundOption> =
      listOf(SoundOption(set = null)) +
        packChoices(SoundSet.entries, SoundSet::pack, sounds, standing, storeOpen, selling, prices)
          .map { SoundOption(it.value, it.usable, it.price) }

    val soundOption: SoundOption?
      get() = soundOptions.firstOrNull { it.set == sounds }
  }

  private companion object {
    val HeardSamples = listOf(SoundDemo.TapeIn, SoundDemo.Play)
  }

  internal sealed interface Event {
    data class OpenPack(
      val pack: Pack,
    ) : Event
  }
}

// Names the choice of no set in a usage count.
private const val MatchTheDeck = "match_deck"
