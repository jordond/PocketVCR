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
import com.pocketvcr.core.domain.export.ExportSession
import com.pocketvcr.core.domain.membership.GateRequests
import com.pocketvcr.core.domain.tape.prepare.PrepareParts
import com.pocketvcr.core.domain.tape.shelf.TapeRemovals
import com.pocketvcr.core.ktx.launchReporting
import com.pocketvcr.core.model.analytics.AnalyticsEvent
import com.pocketvcr.core.model.analytics.StoreDoor
import com.pocketvcr.core.model.analytics.TapeEdit
import com.pocketvcr.core.model.analytics.token
import com.pocketvcr.core.model.config.StoreTarget
import com.pocketvcr.core.model.export.ExportState
import com.pocketvcr.core.model.membership.Gate
import com.pocketvcr.core.model.membership.Standing
import com.pocketvcr.core.model.store.StoreItem
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.TapeRestoreOutcome
import com.pocketvcr.core.model.tape.shelf.ShelfNotice
import com.pocketvcr.core.model.tape.shelf.ShelfOrder
import com.pocketvcr.core.model.tape.shelf.ShelfView
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.feature.library.ui.common.FailedAdds
import com.pocketvcr.feature.library.ui.common.TapeSummary
import com.pocketvcr.feature.library.ui.common.failedByTape
import com.pocketvcr.feature.library.ui.common.unmadeByTape
import com.pocketvcr.feature.library.ui.shelf.ShelfAdds.AddStart
import com.pocketvcr.feature.library.ui.shelf.components.PulledSpine
import dev.stateholder.extensions.viewmodel.UiStateViewModel
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

private val Log = Logger.withTag("ShelfModel")

@Inject
@ContributesIntoMap(AppScope::class, binding<ViewModel>())
@ViewModelKey
internal class ShelfModel(
  repository: TapeRepository,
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
  private val gates: GateRequests,
) : UiStateViewModel<ShelfModel.State, ShelfModel.Event>(
    State(standing = membership.standing.value, storeOpen = membership.storeOpen),
  ) {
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
    when (adding.begin(state.value.full)) {
      AddStart.Ask -> emit(Event.AskAccess)
      AddStart.Waiting -> Unit
      AddStart.ShelfFull -> emit(Event.OpenGate(Gate.Shelf))
    }
  }

  fun addVideo() {
    val next = adding.open(state.value.pickerRoom)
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
    if (state.value.full) emit(Event.OpenGate(Gate.Shelf)) else emit(Event.OpenGridFor(id))
  }

  /**
   * Takes effect at once. The screen offers Undo while [State.removed] has the tape, which is [restore].
   */
  fun remove(id: TapeId) {
    closeActions()
    putBack()
    keepMissing()
    viewModelScope.launchReporting(Log, "Could not remove a tape", onFailure = ::sayFailed) {
      removals.remove(id)
      analytics.track(AnalyticsEvent.TapeEdited(TapeEdit.TapeDeleted))
    }
  }

  /**
   * Puts [tape] back, unless a guest's shelf has filled up since, and then it cannot come back.
   */
  fun restore(tape: Tape) {
    val standing = state.value.standing
    val failed = {
      if (removals.offered.value.any { it.id == tape.id }) updateState { it.copy(removedAgain = it.removedAgain + 1) }
      sayFailed()
    }
    viewModelScope.launchReporting(Log, "Could not put a removed tape back", onFailure = failed) {
      if (removals.restore(tape.id, standing) == TapeRestoreOutcome.ShelfFull) emit(Event.NotRestored)
    }
  }

  /**
   * Ends every open Undo offer, which makes those removals final. Call it only when the shelf is gone for good.
   */
  fun closeOffers() {
    removals.closeAll()
  }

  override fun onCleared() {
    closeOffers()
  }

  fun load() = reading.load()

  private fun sayFailed() = emit(Event.Failed)

  private fun tape(id: TapeId): Tape? = state.value.tapes.firstOrNull { it.id == id }

  private fun updateShelf(transform: (State) -> State) {
    updateState { transform(it).withSummaries() }
  }

  internal enum class Phase { Loading, Loaded, Failed }

  fun openGate(gate: Gate) = gates.request(gate)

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
    val adds: FailedAdds = FailedAdds(),
    // Videos whose copy is waited for, being made, stopped or failed. None counts as ready.
    val unmade: Map<TapeId, Set<PartId>> = emptyMap(),
    val summaries: Map<TapeId, TapeSummary> = emptyMap(),
    val export: ExportState.Running? = null,
    val incoming: Incoming? = null,
    val standing: Standing = Standing(),
    val storeOpen: Boolean = false,
    // Null where the store is closed or the config switches the button off.
    val storeButton: StoreButton? = null,
    val flyer: PromoFlyer? = null,
  )

  @Immutable
  internal data class GuestCount(
    val videos: Int,
    val limit: Int,
  ) {
    companion object {
      const val ShownFrom = 4
    }
  }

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

    data object OpenGrid : Event

    data class OpenPicker(
      // Number of videos that fit on one new tape.
      val limit: Int,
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

    data object NotRestored : Event

    data class Noticed(
      val notice: ShelfNotice,
    ) : Event

    data object UsageCountsNotice : Event

    data class OpenGate(
      val gate: Gate,
    ) : Event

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
