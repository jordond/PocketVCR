package com.pocketvcr.feature.membership.ui.pack

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.config.SeeStore
import com.pocketvcr.core.domain.export.OnScreenText
import com.pocketvcr.core.domain.export.exportSource
import com.pocketvcr.core.domain.look.TapeFormat
import com.pocketvcr.core.domain.look.VhsLook
import com.pocketvcr.core.domain.membership.MembershipRepository
import com.pocketvcr.core.domain.settings.SoundSet
import com.pocketvcr.core.domain.store.ComparedFrames
import com.pocketvcr.core.domain.store.FormatComparison
import com.pocketvcr.core.domain.store.Pack
import com.pocketvcr.core.domain.store.PackKind
import com.pocketvcr.core.domain.store.item
import com.pocketvcr.core.domain.tape.PartToPlay
import com.pocketvcr.core.domain.tape.SettleFrame
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.TapeLabels
import com.pocketvcr.core.domain.tape.TapeRepository
import com.pocketvcr.core.platform.media.ExportPreviewer
import com.pocketvcr.core.platform.media.Thumbnail
import com.pocketvcr.core.platform.media.ThumbnailOutcome
import com.pocketvcr.core.platform.media.tapeLabelMoment
import com.pocketvcr.core.platform.sound.SoundEffects
import com.pocketvcr.core.platform.sound.SoundSample
import com.pocketvcr.feature.membership.domain.BuyFlow
import com.pocketvcr.feature.membership.ui.SaleModel
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** The customer's own tape that a pack is shown on, where a pack is shown on one. */
@Immutable
internal data class PackSample(
  /** The newest tape on the shelf, or null for an empty shelf. */
  val tape: Tape? = null,
  val picture: ImageBitmap? = null,
  /** One frame of the tape as VHS and as the pack's format, for a format pack. */
  val split: FormatSplit? = null,
  /** The tape or its pictures are still being made, so the page keeps their place. */
  val pending: Boolean = false,
)

@Immutable
internal data class FormatSplit(
  val house: ImageBitmap,
  val format: ImageBitmap,
)

/** A pack's page, where it is shown and bought (screens.md section 10g). */
@Inject
@ContributesIntoMap(AppScope::class, binding<ViewModel>())
@ViewModelKey
internal class PackModel(
  repository: MembershipRepository,
  buyFlow: BuyFlow,
  private val tapes: TapeRepository,
  private val labels: TapeLabels,
  private val comparison: FormatComparison,
  private val sounds: SoundEffects,
  private val settleFrame: SettleFrame,
  seeStore: SeeStore,
) : SaleModel(repository, buyFlow, seeStore, item = null) {
  private var heard: SoundSet? = null

  private val shown = MutableStateFlow(PackSample(pending = true))
  private var compared: ComparedFrames? = null
  private var opened = false

  val sample: StateFlow<PackSample> = shown.asStateFlow()

  /** Only the first call has an effect. */
  fun open(pack: Pack) {
    if (opened) return
    opened = true
    heard = SoundSet.entries.firstOrNull { it.pack == pack }
    sell(pack.item)
    viewModelScope.launch {
      // The sample is drawn in the tape's frame, which is its first video's shape once that is known.
      val newest = tapes.tapes.first().firstOrNull()
      if (newest == null) {
        shown.value = PackSample()
        return@launch
      }
      val tape = settleFrame(newest)
      val pictured = pack.kind == PackKind.Sleeves || pack.kind == PackKind.Formats
      shown.value = PackSample(tape, pending = pictured)
      when (pack.kind) {
        PackKind.Sleeves -> shown.value = PackSample(tape, labels.picture(tape))
        PackKind.Formats -> shown.value = PackSample(tape, split = split(tape, pack))
        PackKind.Decks, PackKind.Sounds -> Unit
      }
    }
  }

  /** Plays [sample] of a sound pack's set, which is how it is heard before it is bought. */
  fun hear(sample: SoundSample) {
    sounds.audition(heard ?: return, sample)
  }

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
}
