package com.pocketvcr.feature.library.ui

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.analytics.Analytics
import com.pocketvcr.core.domain.analytics.AnalyticsEvent
import com.pocketvcr.core.domain.analytics.MediaAccessAnswer
import com.pocketvcr.core.domain.analytics.StoreDoor
import com.pocketvcr.core.domain.analytics.TapeEdit
import com.pocketvcr.core.domain.analytics.UsageCounts
import com.pocketvcr.core.domain.analytics.token
import com.pocketvcr.core.domain.config.Placement
import com.pocketvcr.core.domain.config.PromoId
import com.pocketvcr.core.domain.config.ReadDisplay
import com.pocketvcr.core.domain.config.StoreDisplayRepository
import com.pocketvcr.core.domain.config.StoreTarget
import com.pocketvcr.core.domain.export.ExportSession
import com.pocketvcr.core.domain.export.ExportState
import com.pocketvcr.core.domain.library.LibraryAccess
import com.pocketvcr.core.domain.library.LibraryWatch
import com.pocketvcr.core.domain.membership.Gate
import com.pocketvcr.core.domain.membership.GuestLimits
import com.pocketvcr.core.domain.membership.MembershipRepository
import com.pocketvcr.core.domain.membership.Standing
import com.pocketvcr.core.domain.membership.canAdd
import com.pocketvcr.core.domain.settings.SettingsRepository
import com.pocketvcr.core.domain.store.StoreItem
import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.core.domain.tape.PrepareParts
import com.pocketvcr.core.domain.tape.ShelfNotice
import com.pocketvcr.core.domain.tape.ShelfNotices
import com.pocketvcr.core.domain.tape.ShelfOrder
import com.pocketvcr.core.domain.tape.ShelfView
import com.pocketvcr.core.domain.tape.ShelveVideo
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.TapeAvailability
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.TapeLabels
import com.pocketvcr.core.domain.tape.TapeRemovals
import com.pocketvcr.core.domain.tape.TapeRepository
import com.pocketvcr.core.domain.tape.TapeRestore
import com.pocketvcr.core.domain.tape.VideoLoss
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.domain.tape.lossOf
import com.pocketvcr.core.domain.tape.sortedFor
import com.pocketvcr.core.domain.tape.stickerOn
import com.pocketvcr.feature.library.domain.LabelPictureCache
import com.pocketvcr.feature.library.ui.ShelfAdds.AddEnd
import com.pocketvcr.feature.library.ui.ShelfAdds.AddStart
import com.pocketvcr.feature.library.ui.grid.PickLimits
import dev.stateholder.extensions.viewmodel.UiStateViewModel
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

/** The shelf (screens.md section 3): the tapes that are stored, and where a new one starts. */
@Inject
@ContributesIntoMap(AppScope::class, binding<ViewModel>())
@ViewModelKey
internal class ShelfModel(
  private val repository: TapeRepository,
  shelveVideo: ShelveVideo,
  labels: TapeLabels,
  private val availability: TapeAvailability,
  private val settings: SettingsRepository,
  private val exports: ExportSession,
  private val library: LibraryWatch,
  private val membership: MembershipRepository,
  private val prepare: PrepareParts,
  private val notices: ShelfNotices,
  private val removals: TapeRemovals,
  readDisplay: ReadDisplay,
  private val storeDisplay: StoreDisplayRepository,
  private val usageCounts: UsageCounts,
  private val analytics: Analytics,
) : UiStateViewModel<ShelfModel.State, ShelfModel.Event>(
    State(standing = membership.standing.value, storeOpen = membership.storeOpen),
  ) {
  private var loading: Job? = null
  private var checkedVideos: Set<VideoRef>? = null
  private var checking: Job? = null
  private var watching: Job? = null

  /** A flyer was put away or followed on this visit, so the next one waits for the next visit. */
  private val flyerHeld = MutableStateFlow(false)

  /** The promo whose flyer was counted as shown on this visit. */
  private var flyerCounted: PromoId? = null

  /** The library's access as it was last counted. */
  private var accessCounted: LibraryAccess? = null

  /** Counts the visits, so the clock is read again on each and a promo that started or ended since is followed. */
  private val visits = MutableStateFlow(0)

  private val labelPictures = LabelPictureCache(labels, viewModelScope)
  private val adds = ShelfAdds(shelveVideo, library)

  init {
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
    labelPictures.pictures.mergeState { state, pictures -> state.copy(pictures = pictures) }
    membership.standing.mergeState { state, standing -> state.copy(standing = standing) }
    settings.settings
      .map { it.shelfView }
      .distinctUntilChanged()
      .mergeState { state, view -> state.copy(view = view) }
    // Collected here and not on the player, so the news never arrives over a tape that is playing.
    viewModelScope.launch { membership.arrivals.collect { emit(Event.Arrived(it)) } }
    // Collected here, so what ended while another screen was in front is said on the shelf, once.
    viewModelScope.launch { notices.notices.collect { emit(Event.Noticed(it)) } }
    // The intro's last card carries the notice of the usage counts. An intro that was skipped
    // before it leaves the notice to be said here, once.
    if (usageCounts.available) {
      viewModelScope.launch {
        if (!settings.stored().usageCountsNoticeShown) {
          emit(Event.UsageCountsNotice)
          usageCounts.markNoticeShown()
        }
      }
    }
    combine(readDisplay(visits), flyerHeld) { reading, held ->
      val store = reading?.store?.onShelf(reading.facts, reading.seen) ?: ShelfStore(button = null, flyer = null)
      if (held) store.copy(flyer = null) else store
    }.distinctUntilChanged()
      .mergeState { state, store -> state.copy(storeButton = store.button, flyer = store.flyer) }
    watchLibrary()
    load()
  }

  fun retry() = load()

  /**
   * What the system picker brought when the library cannot be listed. One video is put on the shelf
   * as it always was, and several go to the grid, which tapes them onto one tape in the order
   * the system hands them back.
   */
  fun picked(videos: List<VideoRef>) {
    when (videos.size) {
      0 -> Unit
      1 -> add(videos.single())
      else -> emit(Event.TapeSeveral(videos))
    }
  }

  /** Puts [video] on the shelf, where the screen tapes it and leaves it. */
  fun add(video: VideoRef) {
    viewModelScope.launch {
      when (val end = adds.add(video)) {
        is AddEnd.Made -> {
          shelve(end.tape)
        }
        is AddEnd.Said -> {
          updateState { it.copy(incoming = null) }
          emit(end.event)
        }
      }
    }
  }

  /**
   * A tape that was just made is to be taped onto the shelf. Its sleeve is not shown until then,
   * and the taping starts once its picture is ready or cannot be made.
   */
  fun shelve(id: TapeId) {
    if (state.value.incoming?.let { it.tape == id && it.ready } == true) return
    updateState { it.copy(incoming = Incoming(id)) }
    viewModelScope.launch {
      val tape = state.first { shelf -> shelf.tapes.any { it.id == id } }.tapes.first { it.id == id }
      labelPictures.await(tape)
      // Taken with the word to tape, so the sleeve is not taped on before its picture is in the state.
      val pictures = labelPictures.pictures.value
      updateState {
        if (it.incoming?.tape == id) it.copy(incoming = Incoming(id, ready = true), pictures = pictures) else it
      }
    }
  }

  /** The taping of the incoming tape has begun, which shows and hides its sleeve from here. */
  fun shelved() {
    updateState { it.copy(incoming = null) }
  }

  /** Whether "Add a video" may ask for access now. A guest whose shelf is full is told how to keep more instead. */
  fun beginAddVideo(): Boolean =
    when (adds.begin(state.value.full)) {
      AddStart.Ask -> {
        true
      }
      AddStart.Waiting -> {
        false
      }
      AddStart.ShelfFull -> {
        emit(Event.OpenGate(Gate.Shelf))
        false
      }
    }

  /**
   * Where "Add a video" leads once access has been asked for: the grid where the library can be
   * listed, otherwise the picker. The answer may have changed which tapes can be reached.
   */
  fun addVideo() {
    countAccess()
    watchLibrary()
    recheck()
    emit(adds.open(state.value.pickerRoom))
  }

  /**
   * What the library's access is as "Add a video" goes on, counted when it is first known and when it
   * changes. Where the system picker is the way in nothing was asked, so nothing is counted.
   */
  private fun countAccess() {
    val access = library.access()
    if (access == accessCounted) return
    accessCounted = access
    val answer =
      when (access) {
        LibraryAccess.Full -> MediaAccessAnswer.Full
        LibraryAccess.Limited -> MediaAccessAnswer.Limited
        LibraryAccess.None -> MediaAccessAnswer.Denied
        LibraryAccess.PickerOnly -> return
      }
    analytics.track(AnalyticsEvent.MediaAccessAnswered(answer))
  }

  /** The shelf came back to the front, where a video may have gone since it was last seen. */
  fun resume() =
    checkMissing(
      state.value.tapes
        .flatMap { tape -> tape.parts.map { it.video } }
        .toSet(),
      force = true,
    )

  /** The shelf is in front again, which is a new visit: a flyer that was waiting, or whose time has come, may show now. */
  fun visit() {
    flyerCounted = null
    flyerHeld.value = false
    visits.update { it + 1 }
  }

  /** What the flyer opens, which puts it away unless its promo keeps it until the item is bought. */
  fun openFlyer(): StoreTarget? {
    val flyer = state.value.flyer ?: return null
    analytics.track(AnalyticsEvent.PromoTapped(flyer.promo.value, FlyerPlacement))
    analytics.track(AnalyticsEvent.StoreOpened(StoreDoor.Flyer))
    if (!flyer.keepAfterTap) putAway(flyer)
    return flyer.target
  }

  fun dismissFlyer() {
    state.value.flyer
      ?.takeIf { it.dismissible }
      ?.let {
        analytics.track(AnalyticsEvent.PromoPutAway(it.promo.value, FlyerPlacement))
        putAway(it)
      }
  }

  /** The store was opened from the shelf, by [door]. */
  fun storeOpened(door: StoreDoor) = analytics.track(AnalyticsEvent.StoreOpened(door))

  /** The flyer came into view. Each promo is counted once a visit to the shelf. */
  fun flyerShown() {
    val promo = state.value.flyer?.promo ?: return
    if (promo == flyerCounted) return
    flyerCounted = promo
    analytics.track(AnalyticsEvent.PromoShown(promo.value, FlyerPlacement))
  }

  private fun putAway(flyer: Flyer) {
    flyerHeld.value = true
    viewModelScope.launch { storeDisplay.dismiss(flyer.promo) }
  }

  fun setOrder(order: ShelfOrder) {
    analytics.track(AnalyticsEvent.ShelfChanged(order = token(order.name)))
    viewModelScope.launch { settings.update { it.copy(shelfOrder = order) } }
  }

  fun setView(view: ShelfView) {
    analytics.track(AnalyticsEvent.ShelfChanged(view = token(view.name)))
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
    watching = viewModelScope.launch { library.changes().collect { resume() } }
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
    analytics.track(AnalyticsEvent.TapeEdited(TapeEdit.TapeDeleted))
    viewModelScope.launch { removals.remove(id) }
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
            labelPictures.show(tapes)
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
        val losses = availability.lost(state.value.tapes)
        updateState { state ->
          val outside = losses.mapValues { it.value.outside }.filterValues { it.isNotEmpty() }
          val next = state.withLosses(losses.mapValues { it.value.gone }, outside)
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
    /** Null where the store is closed or the config switches the button off. */
    val storeButton: StoreButton? = null,
    val flyer: Flyer? = null,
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

    /** The notice of the usage counts, for an install that skipped the intro's last card. */
    data object UsageCountsNotice : Event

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

/** The flyer's placement, as the config names it. */
private val FlyerPlacement = Placement.ShelfFlyer.key
