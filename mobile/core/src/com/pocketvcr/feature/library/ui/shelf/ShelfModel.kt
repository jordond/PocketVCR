package com.pocketvcr.feature.library.ui.shelf

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.touchlab.kermit.Logger
import com.pocketvcr.core.data.analytics.Analytics
import com.pocketvcr.core.data.analytics.UsageCounts
import com.pocketvcr.core.data.membership.MembershipRepository
import com.pocketvcr.core.data.settings.SettingsRepository
import com.pocketvcr.core.data.tape.ShelfNotices
import com.pocketvcr.core.data.tape.TapeRepository
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.crash.CannotPlayReports
import com.pocketvcr.core.domain.crash.source
import com.pocketvcr.core.domain.export.ExportSession
import com.pocketvcr.core.domain.tape.ReplaceVideo
import com.pocketvcr.core.domain.tape.prepare.PrepareParts
import com.pocketvcr.core.domain.tape.shelf.TapeRemovals
import com.pocketvcr.core.ktx.launchReporting
import com.pocketvcr.core.model.analytics.AnalyticsEvent
import com.pocketvcr.core.model.analytics.StoreDoor
import com.pocketvcr.core.model.analytics.TapeEdit
import com.pocketvcr.core.model.analytics.token
import com.pocketvcr.core.model.config.StoreTarget
import com.pocketvcr.core.model.export.ExportState
import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.store.StoreItem
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.ReplaceVideoOutcome
import com.pocketvcr.core.model.tape.ReplacedVideo
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.TapeLimits
import com.pocketvcr.core.model.tape.shelf.ShelfNotice
import com.pocketvcr.core.model.tape.shelf.ShelfOrder
import com.pocketvcr.core.model.tape.shelf.ShelfView
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.feature.library.ui.common.FailedAdds
import com.pocketvcr.feature.library.ui.common.TapeSummary
import com.pocketvcr.feature.library.ui.common.failedByTape
import com.pocketvcr.feature.library.ui.common.unmadeByTape
import com.pocketvcr.feature.library.ui.shelf.components.PulledSpine
import com.pocketvcr.ui.cannotplay.CannotPlay
import com.pocketvcr.ui.cannotplay.CannotPlayPrompt
import dev.stateholder.extensions.viewmodel.UiStateViewModel
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

private val Log = Logger.withTag("ShelfModel")

@Inject
@ContributesIntoMap(AppScope::class, binding<ViewModel>())
@ViewModelKey
internal class ShelfModel(
  private val repository: TapeRepository,
  private val settings: SettingsRepository,
  exports: ExportSession,
  private val membership: MembershipRepository,
  prepare: PrepareParts,
  notices: ShelfNotices,
  private val removals: TapeRemovals,
  private val usageCounts: UsageCounts,
  private val analytics: Analytics,
  private val adding: ShelfAdds,
  pictureCache: LabelPictureCache.Factory,
  storePresence: ShelfStorePresence.Factory,
  shelfLosses: ShelfLosses.Factory,
  reports: CannotPlayReports,
  private val replaceVideo: ReplaceVideo,
) : UiStateViewModel<ShelfModel.State, ShelfModel.Event>(
    State(),
  ) {
  private val prompt =
    CannotPlayPrompt(
      reports,
      viewModelScope,
      shown = { state.value.cannotPlay },
      show = { shown -> updateState { it.copy(cannotPlay = shown) } },
      sent = { emit(Event.ReportSent) },
    )

  /**
   * False where no report can be sent, so the dialog does not offer one.
   */
  val canSendReports: Boolean get() = prompt.canSend

  /**
   * Puts up the dialog for a video that could not be made into a tape.
   */
  fun couldNotRead() {
    prompt.failed(MediaError.Unreadable)
  }

  fun sendCannotPlay() = prompt.send()

  fun dismissCannotPlay() = prompt.dismiss()

  private var foundClock: Job? = null

  private val labelPictures = pictureCache.create(viewModelScope)
  private val presence = storePresence.create(viewModelScope, ::sayFailed)
  private val losses = shelfLosses.create(viewModelScope) { state.value.tapes }
  private val incoming = ShelfIncoming(viewModelScope, adding, labelPictures, state, ::updateState, ::emit)
  private val reading =
    ShelfReading(
      scope = viewModelScope,
      repository = repository,
      settings = settings,
      adding = adding,
      labelPictures = labelPictures,
      losses = losses,
      updateState = ::updateState,
      updateShelf = ::updateShelf,
    )

  init {
    // The shelf shows whole percent, so a step smaller than one is not worth a new state.
    exports.state
      .map { it as? ExportState.Running }
      .distinctUntilChanged { old, new -> old?.tape == new?.tape && old?.percent == new?.percent }
      .mergeState { state, export -> state.copy(export = export) }
    prepare.parts
      .map { it.failedByTape() to it.unmadeByTape() }
      .distinctUntilChanged()
      .mergeState { state, (failed, unmade) ->
        state.copy(adds = state.adds.copy(failed = failed), unmade = unmade).withSummaries()
      }
    // Read together, so the Undo says at once that a last copy goes with the tape.
    removals.offered.mergeState { state, offered ->
      state.copy(removed = offered, lastCopies = removals.lastCopies.value)
    }
    labelPictures.pictures.mergeState { state, pictures -> state.copy(pictures = pictures) }
    settings.settings
      .map { it.shelfView }
      .distinctUntilChanged()
      .mergeState { state, view -> state.copy(view = view) }
    // Collected here and not on the player, so the news never arrives over a tape that is playing.
    viewModelScope.launch { membership.arrivals.collect { emit(Event.Arrived(it)) } }
    // Collected here, so what ended while another screen was in front is said on the shelf, once.
    viewModelScope.launch { notices.notices.collect { emit(Event.Noticed(it)) } }
    // The intro's last card says the usage counts notice. An intro skipped before it leaves it to the shelf, once.
    if (usageCounts.available) {
      viewModelScope.launchReporting(Log, "Could not read whether the usage counts notice was shown") {
        if (!settings.stored().usageCountsNoticeShown) {
          emit(Event.UsageCountsNotice)
          usageCounts.markNoticeShown()
        }
      }
    }
    presence.store.mergeState { state, store -> state.copy(storeButton = store.button, flyer = store.flyer) }
    losses.found.mergeState { state, found -> state.withFound(found) }
    losses.watch()
    load()
  }

  /**
   * Takes what the system picker brought when the library cannot be listed. The grid tapes several
   * [videos] onto one tape in the order the system gave them.
   */
  fun picked(videos: List<VideoRef>) {
    Log.i { "The system picker brought ${videos.size} video(s), from ${videos.map { it.source }.distinct()}" }
    when (videos.size) {
      0 -> Unit
      1 -> add(videos.single())
      else -> emit(Event.TapeSeveral(videos))
    }
  }

  fun add(video: VideoRef) = incoming.add(video)

  fun shelve(id: TapeId) = incoming.shelve(id)

  fun shelved() = incoming.shelved()

  fun beginAddVideo() {
    if (adding.begin()) emit(Event.AskAccess)
  }

  fun addVideo() {
    val next = adding.open()
    // The access answer may have changed which tapes can be reached.
    losses.watch()
    resume()
    emit(next)
  }

  /**
   * Call when the shelf is back in front or the photo selection closed: a video may have gone since,
   * or one outside the selection may have been allowed.
   */
  fun resume() {
    losses.recheck()
  }

  /**
   * Call each time the shelf is in front again. Each call is a new visit, on which a waiting flyer
   * may show.
   */
  fun visit() {
    presence.visit()
  }

  fun openFlyer() {
    val flyer = state.value.flyer ?: return
    presence.open(flyer)
    emit(Event.OpenStore(flyer.target))
  }

  fun dismissFlyer() {
    state.value.flyer?.let(presence::dismiss)
  }

  fun storeOpened(door: StoreDoor) {
    presence.storeOpened(door)
  }

  fun flyerShown() {
    state.value.flyer?.let(presence::shown)
  }

  fun setOrder(order: ShelfOrder) {
    viewModelScope.launchReporting(Log, "Could not keep the shelf's order", onFailure = ::sayFailed) {
      settings.update { it.copy(shelfOrder = order) }
      analytics.track(AnalyticsEvent.ShelfChanged(order = token(order.name)))
    }
  }

  fun setView(view: ShelfView) {
    putBack()
    viewModelScope.launchReporting(Log, "Could not keep the shelf's view", onFailure = ::sayFailed) {
      settings.update { it.copy(shelfView = view) }
      analytics.track(AnalyticsEvent.ShelfChanged(view = token(view.name)))
    }
  }

  fun pull(
    id: TapeId,
    spine: Rect,
    tiltDegrees: Float = 0f,
  ) {
    if (tape(id) != null) updateState { it.copy(pulled = PulledSpine(id, spine, tiltDegrees)) }
  }

  fun putBack() {
    updateState { it.copy(pulled = null) }
  }

  fun keepMissing() {
    updateState { it.copy(asking = null) }
  }

  // The tape whose video the system picker is open to find.

  /**
   * Opens the picker for the video of the missing tape being asked about. Only a tape of one is offered it: a tape of
   * several replaces a video from its list.
   */
  fun findVideo() {
    val tape = state.value.asking?.takeIf { it.parts.size == 1 } ?: return
    keepMissing()
    emit(Event.FindVideo(tape.id))
  }

  /**
   * Puts the first of [videos] on tape [id], the one [findVideo] was for, in place of its missing video. A pick the
   * tape holds already or that cannot be read is refused as a video that cannot be read. Reads the tape from the
   * repository, since a pick can come back to a new process before the shelf has loaded.
   */
  fun foundVideo(
    id: TapeId,
    videos: List<VideoRef>,
  ) {
    val video = videos.firstOrNull() ?: return
    viewModelScope.launchReporting(Log, "Could not put the found video on a tape", onFailure = ::sayFailed) {
      val part =
        repository
          .tape(id)
          .first()
          ?.parts
          ?.singleOrNull() ?: return@launchReporting
      when (val outcome = replaceVideo(id, part.id, video)) {
        is ReplaceVideoOutcome.Replaced -> offerFound(outcome.replaced)
        ReplaceVideoOutcome.Unreadable, ReplaceVideoOutcome.AlreadyOnTape -> couldNotRead()
        ReplaceVideoOutcome.Gone -> Unit
      }
    }
  }

  // A newer find ends the offer of the one before.
  private fun offerFound(replaced: ReplacedVideo) {
    endFound()?.let(::discardFound)
    updateState { it.copy(found = replaced) }
    foundClock =
      viewModelScope.launch {
        delay(TapeLimits.UndoWindow)
        updateState { it.copy(found = null) }
        discardFound(replaced)
      }
  }

  private fun discardFound(replaced: ReplacedVideo) {
    viewModelScope.launchReporting(Log, "Could not discard a replaced video") { replaceVideo.discard(replaced) }
  }

  private fun endFound(): ReplacedVideo? {
    foundClock?.cancel()
    val open = state.value.found
    updateState { it.copy(found = null) }
    return open
  }

  /**
   * Puts the tape back to its missing video while [State.found] offers it, so another can be picked.
   */
  fun undoFound() {
    val replaced = endFound() ?: return
    val failed = {
      updateState { it.copy(foundAgain = it.foundAgain + 1) }
      offerFound(replaced)
      sayFailed()
    }
    viewModelScope.launchReporting(Log, "Could not undo a found video", onFailure = failed) {
      if (!replaceVideo.undo(replaced)) sayFailed()
    }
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

  /**
   * Call when the list of [id] opens: that is where a failed add is seen, so it stops being news.
   */
  fun seeFailures(id: TapeId) {
    closeActions()
    updateShelf { state -> state.copy(adds = state.adds.seeing(id)) }
  }

  fun trim(id: TapeId) {
    val tape = tape(id) ?: return
    closeActions()
    val menu =
      state.value.summaries[id]
        ?.menu()
        .orEmpty()
    if (TapeMenuItem.Trim !in menu) return
    tape.parts.singleOrNull()?.let { emit(Event.OpenTrim(tape.id, it.id)) }
  }

  fun addVideos(id: TapeId) {
    closeActions()
    emit(Event.OpenGridFor(id))
  }

  /**
   * Takes effect at once. The screen offers Undo while [State.removed] has the tape, which is [restore].
   */
  fun remove(id: TapeId) {
    closeActions()
    putBack()
    keepMissing()
    val tape = tape(id)
    val copied = state.value.copyOnlyParts[id].orEmpty()
    viewModelScope.launchReporting(Log, "Could not remove a tape", onFailure = ::sayFailed) {
      removals.remove(id, lastCopy = tape != null && tape.holdsLastCopy(copied))
      analytics.track(AnalyticsEvent.TapeEdited(TapeEdit.TapeDeleted))
    }
  }

  fun restore(tape: Tape) {
    val failed = {
      if (removals.offered.value.any { it.id == tape.id }) updateState { it.copy(removedAgain = it.removedAgain + 1) }
      sayFailed()
    }
    viewModelScope.launchReporting(Log, "Could not put a removed tape back", onFailure = failed) {
      removals.restore(tape.id)
    }
  }

  /**
   * Ends every open Undo offer, which makes those removals final. Call it only when the shelf is gone for good.
   */
  fun closeOffers() {
    removals.closeAll()
    replaceVideo.closeAll()
  }

  override fun onCleared() {
    closeOffers()
  }

  fun load() = reading.load()

  private fun sayFailed() = emit(Event.Failed)

  // Asks with the rule the discard keeps a copy by: a copy goes when nothing else on the shelf or on offer holds its video.
  private suspend fun Tape.holdsLastCopy(copied: Set<PartId>): Boolean {
    val own = parts.mapTo(mutableSetOf()) { it.id }
    return parts.any { it.id in copied && !repository.holdsElsewhere(it.video, own) }
  }

  private fun tape(id: TapeId): Tape? = state.value.tapes.firstOrNull { it.id == id }

  private fun updateShelf(transform: (State) -> State) {
    updateState { transform(it).withSummaries() }
  }

  internal enum class Phase { Loading, Loaded, Failed }

  @Immutable
  internal data class State(
    val phase: Phase = Phase.Loading,
    val slow: Boolean = false,
    val order: ShelfOrder = ShelfOrder.RecentlyPlayed,
    val view: ShelfView = ShelfView.Sleeves,
    val pulled: PulledSpine? = null,
    val tapes: List<Tape> = emptyList(),
    val goneParts: Map<TapeId, Set<PartId>> = emptyMap(),
    val missing: Set<TapeId> = emptySet(),
    // Missing tapes with a video the user may have left out of a limited selection.
    val outside: Set<TapeId> = emptySet(),
    val outsideParts: Map<TapeId, Set<PartId>> = emptyMap(),
    // Videos that are gone and play from the tape's own copy. Only the tape details say so, not the shelf.
    val copyOnlyParts: Map<TapeId, Set<PartId>> = emptyMap(),
    val asking: Tape? = null,
    // A tape is absent until its picture is ready, and stays absent when none can be made.
    val pictures: Map<TapeId, ImageBitmap> = emptyMap(),
    val actionsFor: Tape? = null,
    // Removed tapes whose Undo is still offered, oldest first. A return to the shelf offers them again.
    val removed: List<Tape> = emptyList(),
    /**
     * Counts the Undo offers made again after a restore failed. The offer can be back before the
     * screen saw it go, so the screen pins every offer in [removed] again when this changes.
     */
    val removedAgain: Int = 0,
    // Removed tapes in [removed] that hold the only copy of a gone video, which goes once the Undo offer does.
    val lastCopies: Set<TapeId> = emptySet(),
    // The found video that can still be undone.
    val found: ReplacedVideo? = null,
    // Counts the times [found] was offered again after an undo failed, as [removedAgain] does.
    val foundAgain: Int = 0,
    val adds: FailedAdds = FailedAdds(),
    // Videos whose copy is waited for, being made, stopped or failed. None counts as ready.
    val unmade: Map<TapeId, Set<PartId>> = emptyMap(),
    val summaries: Map<TapeId, TapeSummary> = emptyMap(),
    val export: ExportState.Running? = null,
    val incoming: Incoming? = null,
    // Null where the store is closed or the config switches the button off.
    val storeButton: StoreButton? = null,
    val flyer: PromoFlyer? = null,
    val cannotPlay: CannotPlay? = null,
  )

  @Immutable
  internal data class Incoming(
    val tape: TapeId,
    val ready: Boolean = false,
  )

  internal sealed interface Event {
    data object AskAccess : Event

    data class OpenStore(
      val target: StoreTarget,
    ) : Event

    data class Play(
      val tape: TapeId,
    ) : Event

    data object Unreadable : Event

    data object ReportSent : Event

    data object OpenGrid : Event

    data object OpenPicker : Event

    /**
     * Opens the system picker for one video, to replace the missing one of [tape].
     */
    data class FindVideo(
      val tape: TapeId,
    ) : Event

    data class TapeSeveral(
      val videos: List<VideoRef>,
    ) : Event

    data class OpenTrim(
      val tape: TapeId,
      val part: PartId,
    ) : Event

    data class OpenGridFor(
      val tape: TapeId,
    ) : Event

    data class Noticed(
      val notice: ShelfNotice,
    ) : Event

    data object UsageCountsNotice : Event

    /**
     * Says a change the user asked for could not be written, and nothing changed.
     */
    data object Failed : Event

    /**
     * Says an order that was on hold came through.
     */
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
