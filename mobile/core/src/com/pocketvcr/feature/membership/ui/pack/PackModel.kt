package com.pocketvcr.feature.membership.ui.pack

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import com.pocketvcr.core.data.membership.MembershipRepository
import com.pocketvcr.core.data.tape.TapeRepository
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.config.SeeStore
import com.pocketvcr.core.domain.store.FormatComparison
import com.pocketvcr.core.domain.tape.play.SettleFrame
import com.pocketvcr.core.domain.tape.sleeve.TapeLabels
import com.pocketvcr.core.model.look.TapeFormat
import com.pocketvcr.core.model.membership.Standing
import com.pocketvcr.core.model.settings.SoundSet
import com.pocketvcr.core.model.store.ComparedFrames
import com.pocketvcr.core.model.store.Pack
import com.pocketvcr.core.model.store.PackKind
import com.pocketvcr.core.model.store.StoreItem
import com.pocketvcr.core.model.store.item
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.platform.sound.SoundDemo
import com.pocketvcr.core.platform.sound.SoundEffects
import com.pocketvcr.feature.membership.ui.ItemOffer
import com.pocketvcr.feature.membership.ui.SaleController
import com.pocketvcr.feature.membership.ui.SaleState
import dev.stateholder.extensions.viewmodel.UiStateViewModel
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactoryKey
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@AssistedInject
internal class PackModel(
  @Assisted pack: Pack,
  repository: MembershipRepository,
  private val sale: SaleController,
  private val tapes: TapeRepository,
  private val labels: TapeLabels,
  private val comparison: FormatComparison,
  private val sounds: SoundEffects,
  private val settleFrame: SettleFrame,
  seeStore: SeeStore,
) : UiStateViewModel<PackModel.State, PackModel.Event>(
    State(repository.standing.value, item = pack.item, sale = sale.now),
  ) {
  private val heard: SoundSet? = SoundSet.entries.firstOrNull { it.pack == pack }
  private var compared: ComparedFrames? = null

  init {
    repository.standing.mergeState { state, standing -> state.copy(standing = standing) }
    sale.state.mergeState { state, sale -> state.copy(sale = sale) }
    loadPrices()
    viewModelScope.launch { seeStore() }
    pack.item?.let(sale::viewed)
    showSampleOf(pack)
  }

  private fun showSampleOf(pack: Pack) {
    viewModelScope.launch {
      // The sample is drawn in the tape's frame, which is its first video's shape once that is known.
      val newest = tapes.tapes.first().firstOrNull()
      if (newest == null) {
        showSample(PackSample())
        return@launch
      }
      val tape = settleFrame(newest)
      val pictured = pack.kind == PackKind.Sleeves || pack.kind == PackKind.Formats
      showSample(PackSample(tape, pending = pictured))
      when (pack.kind) {
        PackKind.Sleeves -> showSample(PackSample(tape, labels.picture(tape)))
        PackKind.Formats -> showSample(PackSample(tape, split = split(tape, pack)))
        PackKind.Decks, PackKind.Sounds -> Unit
      }
    }
  }

  fun loadPrices() {
    viewModelScope.launch { sale.loadPrices() }
  }

  fun buy() {
    val item = state.value.item
    val offer = state.value.offer
    viewModelScope.launch { if (sale.buy(item, offer) && item != null) emit(Event.Bought(item)) }
  }

  fun checkHold() {
    val offer = state.value.offer
    viewModelScope.launch { sale.checkHold(offer) }
  }

  fun dismissNotice() = sale.dismissNotice()

  fun buyAgain() {
    val item = state.value.item
    val offer = state.value.offer
    viewModelScope.launch { if (sale.buyAgain(item, offer) && item != null) emit(Event.Bought(item)) }
  }

  fun hear(sample: SoundDemo) {
    sounds.audition(heard ?: return, sample)
  }

  private fun showSample(sample: PackSample) = updateState { it.copy(sample = sample) }

  private suspend fun split(
    tape: Tape,
    pack: Pack,
  ): FormatSplit? {
    val format = TapeFormat.entries.firstOrNull { it.pack == pack } ?: return null
    val frames = comparison.compare(tape, format) ?: return null
    compared = frames
    return FormatSplit(frames.house, frames.format)
  }

  override fun onCleared() {
    compared?.close()
    compared = null
  }

  @Immutable
  internal data class State(
    val standing: Standing,
    /**
     * Null for a pack that comes with the app, which is not sold.
     */
    val item: StoreItem?,
    val sale: SaleState = SaleState(),
    val sample: PackSample = PackSample(pending = true),
  ) {
    val offer: ItemOffer = sale.offer(item, standing)
  }

  internal sealed interface Event {
    data class Bought(
      val item: StoreItem,
    ) : Event
  }

  @AssistedFactory
  @ManualViewModelAssistedFactoryKey
  @ContributesIntoMap(AppScope::class)
  fun interface Factory : ManualViewModelAssistedFactory {
    fun create(pack: Pack): PackModel
  }
}
