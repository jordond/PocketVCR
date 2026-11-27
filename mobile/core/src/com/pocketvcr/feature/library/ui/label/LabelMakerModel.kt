package com.pocketvcr.feature.library.ui.label

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.analytics.Analytics
import com.pocketvcr.core.domain.analytics.AnalyticsEvent
import com.pocketvcr.core.domain.membership.MembershipRepository
import com.pocketvcr.core.domain.membership.Standing
import com.pocketvcr.core.domain.membership.StorePrices
import com.pocketvcr.core.domain.store.DisplayPrice
import com.pocketvcr.core.domain.store.Pack
import com.pocketvcr.core.domain.store.PackChoice
import com.pocketvcr.core.domain.store.packChoices
import com.pocketvcr.core.domain.store.selling
import com.pocketvcr.core.domain.tape.LabelSticker
import com.pocketvcr.core.domain.tape.Sleeve
import com.pocketvcr.core.domain.tape.SleeveStyle
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.TapeAvailability
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.TapeLabels
import com.pocketvcr.core.domain.tape.TapeRepository
import com.pocketvcr.core.domain.tape.labelOutdated
import dev.stateholder.extensions.viewmodel.UiStateViewModel
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** Names a tape, or puts it back on its date (screens.md section 8, D42). */
@Inject
@ContributesIntoMap(AppScope::class, binding<ViewModel>())
@ViewModelKey
internal class LabelMakerModel(
  private val repository: TapeRepository,
  private val membership: MembershipRepository,
  private val labels: TapeLabels,
  private val availability: TapeAvailability,
  private val analytics: Analytics,
) : UiStateViewModel<LabelMakerModel.State, LabelMakerModel.Event>(
    State(standing = membership.standing.value, selling = membership.selling, prices = membership.knownPrices.value),
  ) {
  private var opened = false

  init {
    membership.standing.mergeState { state, standing -> state.copy(standing = standing) }
    if (membership.storeOpen) {
      viewModelScope.launch {
        val prices = membership.prices()
        updateState { it.copy(prices = prices) }
      }
    }
  }

  /** Starts on the tape [id]. Only the first call has an effect. */
  fun open(id: TapeId) {
    if (opened) return
    opened = true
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

  /** A style that is not owned is not put on the tape: its pack's page is where it is seen. */
  fun setStyle(style: SleeveStyle) {
    val choice = state.value.styles.firstOrNull { it.value == style } ?: return
    if (choice.usable) updateState { it.copy(style = style) } else emit(Event.OpenPack(style.pack))
  }

  /** A sticker that is on comes off. One more than a sleeve holds takes the place of the oldest. */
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

  /** Makes the label's picture again from the video that is first now, without waiting for the label to be stuck on. */
  fun useFirstPicture() {
    val tape = state.value.tape ?: return
    if (!state.value.pictureOutdated || state.value.remaking) return
    updateState { it.copy(remaking = true) }
    viewModelScope.launch {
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
    viewModelScope.launch {
      try {
        repository.relabel(tape.id, name, sleeve, style, stickers)
        // Which parts of the label changed, never what they say.
        analytics.track(
          AnalyticsEvent.LabelSaved(
            title = name != null && name != tape.name,
            sleeve = sleeve != tape.sleeve,
            artwork = style != tape.sleeveStyle || stickers != tape.stickers,
            date = name == null && tape.name != null,
          ),
        )
        emit(Event.Saved)
      } catch (cancelled: CancellationException) {
        throw cancelled
      } catch (_: Exception) {
        emit(Event.Failed)
      } finally {
        updateState { it.copy(saving = false) }
      }
    }
  }

  @Immutable
  internal data class State(
    /** The tape as it was when the screen opened. Null until it has been read. */
    val tape: Tape? = null,
    val name: String = "",
    val sleeve: Sleeve = Sleeve.Magenta,
    val style: SleeveStyle = SleeveStyle.Plain,
    val stickers: List<LabelSticker> = emptyList(),
    val saving: Boolean = false,
    /** The row of the label's picture is shown, which it is for the visit if the picture was outdated when it began. */
    val pictureRow: Boolean = false,
    /** The picture on the label, read only when the row is shown. */
    val picture: ImageBitmap? = null,
    /** The picture is of a video that is no longer first, or of an earlier start of it. */
    val pictureOutdated: Boolean = false,
    val remaking: Boolean = false,
    val standing: Standing = Standing(),
    val selling: Set<Pack> = emptySet(),
    val prices: StorePrices? = null,
  ) {
    /** The styles to pick from. One that is not usable opens its pack's page. */
    val styles: List<PackChoice<SleeveStyle>> =
      packChoices(SleeveStyle.entries, SleeveStyle::pack, tape?.sleeveStyle, standing, selling, prices)

    /** The stickers to pick from: those of the packs that are owned, and those the tape has. */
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
}
