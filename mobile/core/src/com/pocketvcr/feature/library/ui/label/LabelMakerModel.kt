package com.pocketvcr.feature.library.ui.label

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.viewModelScope
import co.touchlab.kermit.Logger
import com.pocketvcr.core.data.analytics.Analytics
import com.pocketvcr.core.data.membership.MembershipRepository
import com.pocketvcr.core.data.tape.TapeRepository
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.membership.GateRequests
import com.pocketvcr.core.domain.store.selling
import com.pocketvcr.core.domain.tape.play.TapeAvailability
import com.pocketvcr.core.domain.tape.sleeve.TapeLabels
import com.pocketvcr.core.ktx.launchReporting
import com.pocketvcr.core.model.analytics.AnalyticsEvent
import com.pocketvcr.core.model.membership.Gate
import com.pocketvcr.core.model.membership.Standing
import com.pocketvcr.core.model.store.Pack
import com.pocketvcr.core.model.store.PackChoice
import com.pocketvcr.core.model.store.StorePrices
import com.pocketvcr.core.model.store.packChoices
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.labelOutdated
import com.pocketvcr.core.model.tape.sleeve.LabelSticker
import com.pocketvcr.core.model.tape.sleeve.Sleeve
import com.pocketvcr.core.model.tape.sleeve.SleeveStyle
import dev.stateholder.extensions.viewmodel.UiStateViewModel
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactoryKey
import kotlinx.coroutines.launch

private val Log = Logger.withTag("LabelMakerModel")

@AssistedInject
internal class LabelMakerModel(
  @Assisted id: TapeId,
  private val repository: TapeRepository,
  private val membership: MembershipRepository,
  private val labels: TapeLabels,
  private val availability: TapeAvailability,
  private val analytics: Analytics,
  private val gates: GateRequests,
) : UiStateViewModel<LabelMakerModel.State, LabelMakerModel.Event>(
    State(
      standing = membership.standing.value,
      selling = membership.selling,
      storeOpen = membership.storeOpen,
      prices = membership.knownPrices.value,
    ),
  ) {
  init {
    membership.standing.mergeState { state, standing -> state.copy(standing = standing) }
    if (membership.storeOpen) {
      viewModelScope.launch {
        val prices = membership.prices()
        updateState { it.copy(prices = prices) }
      }
    }
    viewModelScope.launch {
      repository.tape(id).collect { tape ->
        when {
          tape == null -> {
            emit(Event.Close)
          }
          state.value.tape == null -> {
            val outdated = tape.labelOutdated && tape.parts.first().id !in availability.lost(tape).gone
            updateState {
              it.copy(
                tape = tape,
                name = tape.name.orEmpty(),
                sleeve = tape.sleeve,
                style = tape.sleeveStyle,
                stickers = tape.stickers,
                pictureRow = outdated,
                pictureOutdated = outdated,
              )
            }
            if (outdated) {
              viewModelScope.launch {
                val picture = labels.picture(tape)
                updateState { it.copy(picture = picture) }
              }
            }
          }
        }
      }
    }
  }

  fun setName(name: String) {
    if (state.value.tape == null) return
    updateState { it.copy(name = name.take(MaxNameLength)) }
  }

  fun setSleeve(sleeve: Sleeve) {
    if (state.value.tape == null) return
    updateState { it.copy(sleeve = sleeve) }
  }

  /**
   * Does not put a style that is not owned on the tape: its pack's page is where it is seen, or the members'
   * gate for a members' style.
   */
  fun setStyle(style: SleeveStyle) {
    val choice = state.value.styles.firstOrNull { it.value == style } ?: return
    when {
      choice.usable -> updateState { it.copy(style = style) }
      choice.membersOnly -> gates.request(Gate.MembersPack)
      else -> emit(Event.OpenPack(style.pack))
    }
  }

  /**
   * Puts a sticker on or takes it off. One more than a sleeve holds takes the place of the oldest.
   */
  fun toggleSticker(sticker: LabelSticker) {
    if (sticker !in state.value.tray) return
    updateState { state ->
      val stickers =
        if (sticker in
          state.stickers
        ) {
          state.stickers - sticker
        } else {
          (state.stickers + sticker).takeLast(LabelSticker.MostOnATape)
        }
      state.copy(stickers = stickers)
    }
  }

  /**
   * Makes the label's picture again from the first video, without waiting for the label to be stuck on.
   */
  fun useFirstPicture() {
    val tape = state.value.tape ?: return
    if (!state.value.pictureOutdated || state.value.remaking) return
    updateState { it.copy(remaking = true) }
    viewModelScope.launchReporting(
      Log,
      "Could not make the label's picture again",
      onFailure = { emit(Event.Failed) },
    ) {
      try {
        val made = labels.update(tape.id)
        if (made == null) emit(Event.Failed) else updateState { it.copy(picture = made, pictureOutdated = false) }
      } finally {
        updateState { it.copy(remaking = false) }
      }
    }
  }

  fun save() {
    if (state.value.changed) {
      store(
        state.value.name
          .trim()
          .ifEmpty { null },
      )
    }
  }

  fun useTheDate() = store(null)

  private fun store(name: String?) {
    val tape = state.value.tape ?: return
    val sleeve = state.value.sleeve
    val style = state.value.style
    val stickers = state.value.stickers
    if (state.value.saving) return
    updateState { it.copy(saving = true) }
    viewModelScope.launchReporting(Log, "Could not keep the label", onFailure = { emit(Event.Failed) }) {
      try {
        repository.relabel(tape.id, name, sleeve, style, tape.case, stickers)
        // Records which parts of the label changed, never their text.
        analytics.track(
          AnalyticsEvent.LabelSaved(
            title = name != null && name != tape.name,
            sleeve = sleeve != tape.sleeve,
            artwork = style != tape.sleeveStyle || stickers != tape.stickers,
            date = name == null && tape.name != null,
          ),
        )
        emit(Event.Saved)
      } finally {
        updateState { it.copy(saving = false) }
      }
    }
  }

  @Immutable
  internal data class State(
    val tape: Tape? = null,
    val name: String = "",
    val sleeve: Sleeve = Sleeve.Magenta,
    val style: SleeveStyle = SleeveStyle.Plain,
    val stickers: List<LabelSticker> = emptyList(),
    val saving: Boolean = false,
    // Shown for the whole visit if the picture was outdated when it began.
    val pictureRow: Boolean = false,
    // Read only when the row is shown.
    val picture: ImageBitmap? = null,
    // Of a video that is no longer first, or of an earlier start of it.
    val pictureOutdated: Boolean = false,
    val remaking: Boolean = false,
    val standing: Standing = Standing(),
    val selling: Set<Pack> = emptySet(),
    val storeOpen: Boolean = false,
    val prices: StorePrices? = null,
  ) {
    val styles: List<PackChoice<SleeveStyle>> =
      packChoices(SleeveStyle.entries, SleeveStyle::pack, tape?.sleeveStyle, standing, storeOpen, selling, prices)

    val tray: List<LabelSticker> =
      LabelSticker.entries.filter { standing.owns(it.style.pack) || it in tape?.stickers.orEmpty() }

    val loaded: Boolean
      get() = tape != null

    val changed: Boolean
      get() =
        tape != null &&
          (
            name.trim() != tape.name.orEmpty() ||
              sleeve != tape.sleeve ||
              style != tape.sleeveStyle ||
              stickers != tape.stickers
          )

    val canSave: Boolean
      get() = changed && !saving

    val canUseTheDate: Boolean
      get() = loaded && !saving
  }

  internal sealed interface Event {
    data object Saved : Event

    data object Failed : Event

    data object Close : Event

    data class OpenPack(
      val pack: Pack,
    ) : Event
  }

  companion object {
    const val MaxNameLength = 40
  }

  @AssistedFactory
  @ManualViewModelAssistedFactoryKey
  @ContributesIntoMap(AppScope::class)
  fun interface Factory : ManualViewModelAssistedFactory {
    fun create(id: TapeId): LabelMakerModel
  }
}
