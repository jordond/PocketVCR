package com.pocketvcr.feature.library.ui

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.export.ExportSession
import com.pocketvcr.core.domain.export.ExportState
import com.pocketvcr.core.domain.membership.Gate
import com.pocketvcr.core.domain.membership.GuestLimits
import com.pocketvcr.core.domain.membership.MembershipRepository
import com.pocketvcr.core.domain.membership.Standing
import com.pocketvcr.core.domain.membership.canAdd
import com.pocketvcr.core.domain.settings.SettingsRepository
import com.pocketvcr.core.domain.store.StoreItem
import com.pocketvcr.core.domain.tape.LabelSource
import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.core.domain.tape.PrepareParts
import com.pocketvcr.core.domain.tape.ShelfNotice
import com.pocketvcr.core.domain.tape.ShelfNotices
import com.pocketvcr.core.domain.tape.ShelfOrder
import com.pocketvcr.core.domain.tape.ShelfView
import com.pocketvcr.core.domain.tape.ShelveVideo
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.TapeLabels
import com.pocketvcr.core.domain.tape.TapeRepository
import com.pocketvcr.core.domain.tape.TapeRestore
import com.pocketvcr.core.domain.tape.VideoLoss
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.domain.tape.lossOf
import com.pocketvcr.core.domain.tape.sortedFor
import com.pocketvcr.core.domain.tape.stickerOn
import com.pocketvcr.core.platform.files.VideoAccess
import com.pocketvcr.core.platform.files.VideoLibrary
import com.pocketvcr.core.platform.files.settledChanges
import com.pocketvcr.core.platform.media.RecordedDateReader
import com.pocketvcr.core.platform.media.recordedAtOrNull
import com.pocketvcr.feature.library.ui.grid.PickLimits
import dev.stateholder.extensions.viewmodel.UiStateViewModel
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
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
  shelveVideo: ShelveVideo,
  private val labels: TapeLabels,
  private val access: VideoAccess,
  private val settings: SettingsRepository,
  private val exports: ExportSession,
  private val reader: RecordedDateReader,
  private val library: VideoLibrary,
  private val membership: MembershipRepository,
  private val prepare: PrepareParts,
  private val notices: ShelfNotices,
  private val appScope: CoroutineScope,
) : UiStateViewModel<ShelfModel.State, ShelfModel.Event>(
    State(standing = membership.standing.value, storeOpen = membership.storeOpen),
  ) {
  private var loading: Job? = null
  private val picturing = mutableMapOf<TapeId, Job>()

  /**
   * What each tape's picture was last read for. A picture is read again when its source on the
   * tape changes, and one that could not be made is not tried again until then.
   */
  private val pictured = mutableMapOf<TapeId, LabelSource?>()
  private var checkedVideos: Set<VideoRef>? = null
  private var checking: Job? = null
  private var watching: Job? = null

  private val removals = ShelfRemovals(repository, appScope, viewModelScope)
  private val adds = ShelfAdds(shelveVideo, library, viewModelScope, state, ::updateState, ::emit, ::awaitPicture)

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
    viewModelScope.launch {
      prepare.parts
        .map { it.failedByTape() to it.unmadeByTape() }
        .distinctUntilChanged()
        .collect { (failed, unmade) -> updateState { it.copy(adds = it.adds.copy(failed = failed), unmade = unmade) } }
    }
    removals.offered.mergeState { state, offered -> state.copy(removed = offered) }
    membership.standing.mergeState { state, standing -> state.copy(standing = standing) }
    settings.settings
      .map { it.shelfView }
      .distinctUntilChanged()
      .mergeState { state, view -> state.copy(view = view) }
    // Collected here and not on the player, so the news never arrives over a tape that is playing.
    viewModelScope.launch { membership.arrivals.collect { emit(Event.Arrived(it)) } }
    // Collected here, so what ended while another screen was in front is said on the shelf, once.
    viewModelScope.launch { notices.notices.collect { emit(Event.Noticed(it)) } }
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
          val first = tape.parts.first()
          reader.recordedAtOrNull(first.video)?.let { repository.setRecordedAt(tape.id, first.id, it) }
        }
      settings.update { it.copy(recordedDatesRead = true) }
    } catch (cancelled: CancellationException) {
      throw cancelled
    } catch (_: Exception) {
      return
    }
  }

  /** What the system picker brought when the library cannot be listed. */
  fun picked(videos: List<VideoRef>) = adds.picked(videos)

  /** Puts [video] on the shelf, where the screen tapes it and leaves it. */
  fun add(video: VideoRef) = adds.add(video)

  /** A tape that was just made is to be taped onto the shelf. */
  fun shelve(id: TapeId) = adds.shelve(id)

  /** The taping of the incoming tape has begun, which shows and hides its sleeve from here. */
  fun shelved() = adds.shelved()

  /** Whether "Add a video" may ask for access now. */
  fun beginAddVideo(): Boolean = adds.begin()

  /**
   * Where "Add a video" leads once access has been asked for: the grid where the library can be
   * listed, otherwise the picker. The answer may have changed which tapes can be reached.
   */
  fun addVideo() {
    watchLibrary()
    recheck()
    adds.open()
  }

  /** The shelf came back to the front, where a video may have gone since it was last seen. */
  fun resume() =
    checkMissing(
      state.value.tapes
        .flatMap { tape -> tape.parts.map { it.video } }
        .toSet(),
      force = true,
    )

  fun setOrder(order: ShelfOrder) {
    viewModelScope.launch { settings.update { it.copy(shelfOrder = order) } }
  }

  fun setView(view: ShelfView) {
    putBack()
    viewModelScope.launch { settings.update { it.copy(shelfView = view) } }
  }

  /** Takes [id] off the case of the Shelf view into the hand, from its spine at [spine], tilted by [tilt] degrees. */
  fun pull(
    id: TapeId,
    spine: Rect,
    tilt: Float = 0f,
  ) {
    if (tape(id) != null) updateState { it.copy(pulled = PulledSpine(id, spine, tilt)) }
  }

  /** Puts the tape in hand back on the case. */
  fun putBack() {
    updateState { it.copy(pulled = null) }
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
    // A tape played from the hand is still in it, at rest, when the shelf is back.
    updateState { state -> state.copy(pulled = state.pulled?.takeIf { it.tape == id }?.copy(settled = true)) }
    emit(Event.Play(tape.id))
  }

  fun openActions(id: TapeId) {
    updateState { it.copy(actionsFor = tape(id)) }
  }

  fun closeActions() {
    updateState { it.copy(actionsFor = null) }
  }

  /** The list of [id] is being opened, which is where a failure to add a video is seen. */
  fun seeFailures(id: TapeId) {
    closeActions()
    updateState { state -> state.copy(adds = state.adds.seeing(id)) }
  }

  /** The tape menu's Trim, which is there for a tape of one only. */
  fun trim(id: TapeId) {
    val tape = tape(id) ?: return
    closeActions()
    if (TapeMenuItem.Trim !in state.value.summaryOf(tape).menu()) return
    tape.parts.singleOrNull()?.let { emit(Event.OpenTrim(tape.id, it.id)) }
  }

  /** "Add videos" on a tape. A guest whose shelf is full is told how to keep more before a video is picked. */
  fun addVideos(id: TapeId) {
    closeActions()
    if (state.value.full) emit(Event.OpenGate(Gate.Shelf)) else emit(Event.OpenGridFor(id))
  }

  /** Takes effect at once. The screen offers to undo it while [State.removed] has it, which is [restore]. */
  fun remove(id: TapeId) {
    closeActions()
    putBack()
    keepMissing()
    viewModelScope.launch { removals.remove(id) }
  }

  /** Returns once the picture of [tape] is read, or cannot be. */
  private suspend fun awaitPicture(tape: Tape) {
    picture(listOf(tape))
    picturing[tape.id]?.join()
  }

  private fun picture(tapes: List<Tape>) {
    tapes
      .filter { it.id !in picturing && (it.id !in pictured || pictured[it.id] != it.labelSource) }
      .forEach { tape ->
        pictured[tape.id] = tape.labelSource
        picturing[tape.id] =
          viewModelScope.launch {
            val picture = labels.picture(tape)
            if (picture != null) updateState { it.copy(pictures = it.pictures + (tape.id to picture)) }
            picturing -= tape.id
          }
      }
  }

  /** A guest's shelf that has filled up since does not take the tape back, which then cannot come back. */
  fun restore(tape: Tape) {
    val standing = state.value.standing
    viewModelScope.launch {
      if (removals.restore(tape.id, standing) == TapeRestore.ShelfFull) emit(Event.NotRestored)
    }
  }

  /** The offer to undo a removal closed, so [tape] cannot come back. */
  fun discard(tape: Tape) {
    viewModelScope.launch { removals.discard(tape.id) }
  }

  /** The shelf is gone for good, which is the end of every offer to undo a removal that is still open. */
  fun closeOffers() = removals.closeAll()

  override fun onCleared() {
    closeOffers()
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
              val known = state.tapes.mapTo(mutableSetOf()) { it.id }
              val made = tapes.firstOrNull { it.id !in known }?.takeIf { adds.expecting && state.phase == Phase.Loaded }
              state
                .copy(
                  phase = Phase.Loaded,
                  order = order,
                  tapes = tapes,
                  actionsFor = state.actionsFor?.let { open -> tapes.firstOrNull { it.id == open.id } },
                  incoming = state.incoming ?: made?.let { Incoming(it.id) },
                ).withLosses()
            }
            picture(tapes)
            checkMissing(tapes.flatMap { tape -> tape.parts.map { it.video } }.toSet())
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
          val outside = if (limited) gone.filterTo(mutableSetOf(), access::mayBeOutsideSelection) else emptySet()
          val next = state.withLosses(state.tapes.partsOf(gone), state.tapes.partsOf(outside))
          next.copy(asking = state.asking?.takeIf { it.id in next.missing })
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
    /** How the tapes are laid out. */
    val view: ShelfView = ShelfView.Sleeves,
    /** The tape taken off the case of the Shelf view, in hand. */
    val pulled: PulledSpine? = null,
    /** In the shown [order]. */
    val tapes: List<Tape> = emptyList(),
    /** The videos that cannot be reached, by tape. A tape with none gone has no entry. */
    val goneParts: Map<TapeId, Set<PartId>> = emptyMap(),
    /** The tapes whose every video cannot be reached any more. Set by [withLosses]. */
    val missing: Set<TapeId> = emptySet(),
    /** The missing tapes with a video the user may have left out of a limited selection. Set by [withLosses]. */
    val outside: Set<TapeId> = emptySet(),
    /** The gone videos the user may have left out of a limited selection, by tape. */
    val outsideParts: Map<TapeId, Set<PartId>> = emptyMap(),
    /** The missing tape the user tapped, and is being asked about. */
    val asking: Tape? = null,
    /** A tape is absent until its picture is ready, and stays absent when none can be made. */
    val pictures: Map<TapeId, ImageBitmap> = emptyMap(),
    val actionsFor: Tape? = null,
    /** The removed tapes whose Undo is still offered, oldest first, which a return to the shelf offers again. */
    val removed: List<Tape> = emptyList(),
    val adds: FailedAdds = FailedAdds(),
    /** The videos whose copy is waited for, being made, stopped or failed, by tape, which do not count as ready. */
    val unmade: Map<TapeId, Set<PartId>> = emptyMap(),
    /** An export that is running, for any tape. */
    val export: ExportState.Running? = null,
    /** A tape that was just made and has yet to be taped onto the shelf. */
    val incoming: Incoming? = null,
    val standing: Standing = Standing(),
    val storeOpen: Boolean = false,
  ) {
    /** A guest's shelf with no room for another video. A shelf over the limit keeps its videos. */
    val full: Boolean
      get() = phase == Phase.Loaded && !standing.canAdd(videosOnShelf, adding = 1)

    /**
     * How much of a guest's shelf is used, said once it is most of the way there. It leads to the
     * store, so it is absent where nothing is sold.
     */
    val guestCount: GuestCount?
      get() =
        GuestCount(videosOnShelf, GuestLimits.ShelfVideos)
          .takeIf { storeOpen && !standing.isMember && it.videos >= GuestCount.ShownFrom }

    private val videosOnShelf: Int
      get() = tapes.sumOf { it.parts.size }

    /**
     * How many videos the system picker may bring for one new tape: what a tape holds, and a guest's
     * shelf has room for. A full shelf is told before the picker opens, so there is room for
     * one at least.
     */
    val pickerRoom: Int
      get() =
        PickLimits(onTape = 0, picked = 0, guestShelf = videosOnShelf.takeIf { !standing.isMember })
          .room
          .coerceAtLeast(1)

    /**
     * The one place [missing] and [outside] are set, from the tapes and the gone maps. A set that
     * has not changed keeps its instance, so what takes it does not recompose.
     */
    fun withLosses(
      gone: Map<TapeId, Set<PartId>> = goneParts,
      outsideGone: Map<TapeId, Set<PartId>> = outsideParts,
    ): State {
      val all =
        tapes
          .filter { it.lossOf(gone[it.id].orEmpty()) == VideoLoss.All }
          .mapTo(mutableSetOf()) { it.id }
      val outsideAll = all.filterTo(mutableSetOf()) { it in outsideGone }
      return copy(
        goneParts = gone,
        outsideParts = outsideGone,
        missing = if (all == missing) missing else all,
        outside = if (outsideAll == outside) outside else outsideAll,
      )
    }

    /** How much of [tape]'s video is gone, for its sleeve. */
    fun lossOf(tape: Tape): VideoLoss = tape.lossOf(goneParts[tape.id].orEmpty())

    /** What a tape's sleeve says about its videos. */
    fun summaryOf(tape: Tape): TapeSummary =
      tape.summary(
        goneParts[tape.id].orEmpty(),
        adds.notAddedTo(tape),
        unmade[tape.id].orEmpty(),
        adds.failed[tape.id].orEmpty(),
      )

    val spinner: Boolean
      get() = phase == Phase.Loading && slow

    val sticker: TapeId?
      get() = stickerOn(tapes, missing)
  }

  @Immutable
  internal data class GuestCount(
    val videos: Int,
    val limit: Int,
  ) {
    companion object {
      const val ShownFrom = 4
    }
  }

  /** A new [tape] whose sleeve is not shown yet. It is [ready] to be taped once its picture is. */
  @Immutable
  internal data class Incoming(
    val tape: TapeId,
    val ready: Boolean = false,
  )

  internal sealed interface Event {
    data class Play(
      val tape: TapeId,
    ) : Event

    data object Unreadable : Event

    data object OpenGrid : Event

    /** The system picker, held to [limit] videos, which is how many fit on one new tape. */
    data class OpenPicker(
      val limit: Int,
    ) : Event

    /** The picker brought several [videos], which the grid tapes onto one tape. */
    data class TapeSeveral(
      val videos: List<VideoRef>,
    ) : Event

    data class OpenTrim(
      val tape: TapeId,
      val part: PartId,
    ) : Event

    /** The grid, to add videos to the tape [tape]. */
    data class OpenGridFor(
      val tape: TapeId,
    ) : Event

    /** The tape that was removed could not be put back, since a guest's shelf has no room for it now. */
    data object NotRestored : Event

    data class Noticed(
      val notice: ShelfNotice,
    ) : Event

    data class OpenGate(
      val gate: Gate,
    ) : Event

    /** An order that was on hold came through. */
    data class Arrived(
      val item: StoreItem,
    ) : Event
  }

  companion object {
    val SpinnerDelay = 300.milliseconds
  }
}

private const val PercentOfFraction = 100

private val ExportState.Running.percent: Int
  get() = (fraction * PercentOfFraction).toInt()
