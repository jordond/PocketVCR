package com.pocketvcr.feature.library.ui

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.export.ExportSession
import com.pocketvcr.core.domain.export.ExportState
import com.pocketvcr.core.domain.library.LibraryAccess
import com.pocketvcr.core.domain.settings.SettingsRepository
import com.pocketvcr.core.domain.tape.AddTape
import com.pocketvcr.core.domain.tape.AddTapeOutcome
import com.pocketvcr.core.domain.tape.ShelfOrder
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.TapeRepository
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.domain.tape.sortedFor
import com.pocketvcr.core.domain.tape.stickerOn
import com.pocketvcr.core.platform.files.VideoAccess
import com.pocketvcr.core.platform.files.VideoLibrary
import com.pocketvcr.core.platform.files.settledChanges
import com.pocketvcr.core.platform.media.LabelPictures
import com.pocketvcr.core.platform.media.RecordedDateReader
import com.pocketvcr.core.platform.media.recordedAtOrNull
import com.pocketvcr.ui.navigation.PlayerEntry
import dev.stateholder.extensions.viewmodel.UiStateViewModel
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

/** The shelf (screens.md section 3): the tapes that are stored, and where a new one starts. */
@Inject
@ContributesIntoMap(AppScope::class, binding<ViewModel>())
@ViewModelKey
internal class ShelfModel(
  private val repository: TapeRepository,
  private val addTape: AddTape,
  private val labels: LabelPictures,
  private val access: VideoAccess,
  private val settings: SettingsRepository,
  private val exports: ExportSession,
  private val reader: RecordedDateReader,
  private val library: VideoLibrary,
) : UiStateViewModel<ShelfModel.State, ShelfModel.Event>(State()) {
  private var loading: Job? = null
  private val picturing = mutableMapOf<TapeId, Job>()

  /** Tapes whose picture could not be made. They are not tried again until the shelf is reopened. */
  private val unpictured = mutableSetOf<TapeId>()
  private var checkedVideos: Set<VideoRef>? = null
  private var checking: Job? = null
  private var requesting = false
  private var watching: Job? = null

  init {
    viewModelScope.launch { repository.sweep() }
    viewModelScope.launch { backfillRecordedDates() }
    viewModelScope.launch {
      // The shelf shows whole percent, so a step smaller than one is not worth a new state.
      exports.state
        .map { it as? ExportState.Running }
        .distinctUntilChanged { old, new -> old?.tape == new?.tape && old?.percent == new?.percent }
        .collect { export -> updateState { it.copy(export = export) } }
    }
    watchLibrary()
    load()
  }

  fun retry() = load()

  private suspend fun backfillRecordedDates() {
    try {
      if (settings.stored().recordedDatesRead) return
      repository.tapes
        .first()
        .filter { it.recordedAt == null }
        .forEach { tape ->
          reader.recordedAtOrNull(tape.video)?.let { repository.setRecordedAt(tape.id, it) }
        }
      settings.update { it.copy(recordedDatesRead = true) }
    } catch (cancelled: CancellationException) {
      throw cancelled
    } catch (_: Exception) {
      return
    }
  }

  /** Puts [video] on the shelf and plays it. A video that cannot be read is not kept. */
  fun add(video: VideoRef) {
    viewModelScope.launch {
      when (val outcome = addTape(video)) {
        is AddTapeOutcome.Added -> emit(Event.Play(outcome.tape.id, PlayerEntry.NewTape))
        is AddTapeOutcome.Existing -> emit(Event.Play(outcome.tape.id, PlayerEntry.FromShelf))
        AddTapeOutcome.Unreadable -> emit(Event.Unreadable)
      }
    }
  }

  /** Whether "Add a video" may ask for access now. It may not while an earlier ask has not been answered. */
  fun beginAddVideo(): Boolean {
    if (requesting) return false
    requesting = true
    return true
  }

  /**
   * Where "Add a video" leads once access has been asked for: the grid where the library can be
   * listed, otherwise the picker. The answer may have changed which tapes can be reached.
   */
  fun addVideo() {
    requesting = false
    watchLibrary()
    recheck()
    when (library.access()) {
      LibraryAccess.Full, LibraryAccess.Limited -> emit(Event.OpenGrid)
      LibraryAccess.PickerOnly, LibraryAccess.None -> emit(Event.OpenPicker)
    }
  }

  /** The shelf came back to the front, where a video may have gone since it was last seen. */
  fun resume() =
    checkMissing(
      state.value.tapes
        .map { it.video }
        .toSet(),
      force = true,
    )

  fun setOrder(order: ShelfOrder) {
    viewModelScope.launch { settings.update { it.copy(shelfOrder = order) } }
  }

  /** The photo selection closed, so a video that was outside it may have been allowed. */
  fun recheck() = resume()

  /** Started again once access is answered, because a library that has not been asked about reports no changes. */
  private fun watchLibrary() {
    watching?.cancel()
    watching = viewModelScope.launch { library.settledChanges().collect { resume() } }
  }

  /** The user chose to keep a tape whose video is missing. */
  fun keepMissing() {
    updateState { it.copy(asking = null) }
  }

  fun play(id: TapeId) {
    val tape = tape(id) ?: return
    closeActions()
    if (id in state.value.missing) {
      updateState { it.copy(asking = tape) }
      return
    }
    emit(Event.Play(tape.id))
  }

  fun openActions(id: TapeId) {
    updateState { it.copy(actionsFor = tape(id)) }
  }

  fun closeActions() {
    updateState { it.copy(actionsFor = null) }
  }

  /** Takes effect at once. The screen offers to undo it, which is [restore]. */
  fun remove(id: TapeId) {
    val tape = tape(id) ?: return
    closeActions()
    keepMissing()
    viewModelScope.launch {
      repository.remove(id)
      emit(Event.Removed(tape))
    }
  }

  private fun picture(tapes: List<Tape>) {
    tapes
      .filter { it.id !in state.value.pictures && it.id !in picturing && it.id !in unpictured }
      .forEach { tape ->
        picturing[tape.id] =
          viewModelScope.launch {
            val picture = labels.picture(tape)
            if (picture != null) {
              updateState { it.copy(pictures = it.pictures + (tape.id to picture)) }
            } else {
              unpictured += tape.id
            }
            picturing -= tape.id
          }
      }
  }

  fun restore(tape: Tape) {
    viewModelScope.launch { repository.restore(tape) }
  }

  /** The offer to undo a removal closed, so [tape] cannot come back. */
  fun discard(tape: Tape) {
    viewModelScope.launch { repository.discard(tape) }
  }

  private fun tape(id: TapeId): Tape? = state.value.tapes.firstOrNull { it.id == id }

  private fun load() {
    loading?.cancel()
    updateState { it.copy(phase = Phase.Loading, slow = false) }
    loading =
      viewModelScope.launch {
        launch {
          delay(SpinnerDelay)
          updateState { it.copy(slow = true) }
        }
        val orders = settings.settings.map { it.shelfOrder }.distinctUntilChanged()
        combine(repository.tapes, orders) { tapes, order -> order to tapes.sortedFor(order) }
          .catch { updateState { it.copy(phase = Phase.Failed) } }
          .collect { (order, tapes) ->
            updateState { state ->
              state.copy(
                phase = Phase.Loaded,
                order = order,
                tapes = tapes,
                actionsFor = state.actionsFor?.let { open -> tapes.firstOrNull { it.id == open.id } },
              )
            }
            picture(tapes)
            checkMissing(tapes.map { it.video }.toSet())
          }
      }
  }

  /** Asks only when [videos] differ from the last ask, unless [force] is set. */
  private fun checkMissing(
    videos: Set<VideoRef>,
    force: Boolean = false,
  ) {
    if (!force && videos == checkedVideos) return
    checkedVideos = videos
    checking?.cancel()
    checking =
      viewModelScope.launch {
        val gone = access.missing(videos.toList())
        val limited = access.libraryLimited()
        updateState { state ->
          val ids =
            state.tapes
              .filter { it.video in gone }
              .map { it.id }
              .toSet()
          val outside =
            if (limited) {
              state.tapes
                .filter { it.video in gone && access.mayBeOutsideSelection(it.video) }
                .map { it.id }
                .toSet()
            } else {
              emptySet()
            }
          state.copy(missing = ids, outside = outside, asking = state.asking?.takeIf { it.id in ids })
        }
      }
  }

  internal enum class Phase { Loading, Loaded, Failed }

  @Immutable
  internal data class State(
    val phase: Phase = Phase.Loading,
    /** Loading has gone on long enough to say so. */
    val slow: Boolean = false,
    val order: ShelfOrder = ShelfOrder.RecentlyPlayed,
    /** In the shown [order]. */
    val tapes: List<Tape> = emptyList(),
    /** The tapes whose video cannot be reached any more. */
    val missing: Set<TapeId> = emptySet(),
    /** The missing tapes whose video is a video the user may have left out of a limited selection. */
    val outside: Set<TapeId> = emptySet(),
    /** The missing tape the user tapped, and is being asked about. */
    val asking: Tape? = null,
    /** A tape is absent until its picture is ready, and stays absent when none can be made. */
    val pictures: Map<TapeId, ImageBitmap> = emptyMap(),
    val actionsFor: Tape? = null,
    /** An export that is running, for any tape. */
    val export: ExportState.Running? = null,
  ) {
    val spinner: Boolean
      get() = phase == Phase.Loading && slow

    val sticker: TapeId?
      get() = stickerOn(tapes, missing)
  }

  internal sealed interface Event {
    data class Play(
      val tape: TapeId,
      val entry: PlayerEntry = PlayerEntry.FromShelf,
    ) : Event

    data object Unreadable : Event

    data object OpenGrid : Event

    data object OpenPicker : Event

    data class Removed(
      val tape: Tape,
    ) : Event
  }

  companion object {
    val SpinnerDelay = 300.milliseconds
  }
}

private const val PercentOfFraction = 100

private val ExportState.Running.percent: Int
  get() = (fraction * PercentOfFraction).toInt()
