package com.pocketvcr.feature.library.ui.grid

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.viewModelScope
import co.touchlab.kermit.Logger
import com.pocketvcr.core.data.library.LibraryVideos
import com.pocketvcr.core.data.membership.MembershipRepository
import com.pocketvcr.core.data.settings.SettingsRepository
import com.pocketvcr.core.data.tape.ShelfNotices
import com.pocketvcr.core.data.tape.TapeRepository
import com.pocketvcr.core.data.tape.VideoMatch
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.library.VideoPager
import com.pocketvcr.core.domain.membership.GateRequests
import com.pocketvcr.core.domain.tape.add.LeftOffReader
import com.pocketvcr.core.domain.tape.add.PickedTaping
import com.pocketvcr.core.domain.tape.add.ShelveVideo
import com.pocketvcr.core.domain.tape.sleeve.TapeLabels
import com.pocketvcr.core.model.library.DeviceVideo
import com.pocketvcr.core.model.library.DeviceVideoId
import com.pocketvcr.core.model.library.LibraryAccess
import com.pocketvcr.core.model.library.PagePhase
import com.pocketvcr.core.model.membership.Gate
import com.pocketvcr.core.model.tape.TapeCase
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.add.NewLabel
import com.pocketvcr.core.model.tape.add.TapeReuse
import com.pocketvcr.core.model.tape.sleeve.Sleeve
import com.pocketvcr.core.model.tape.video.VideoKey
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.media.TapePlayer
import com.pocketvcr.core.platform.media.TapePlayerFactory
import com.pocketvcr.feature.library.ui.grid.components.LeftOffRows
import com.pocketvcr.feature.library.ui.label.LabelMakerModel
import com.pocketvcr.ui.taping.TapingCount
import dev.stateholder.extensions.viewmodel.UiStateViewModel
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactoryKey
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlin.time.Duration

private val Log = Logger.withTag("VideoGridModel")

// Sleeve picture size for the taping card when no cell has asked for one.
private const val SleevePicturePx = 512

/**
 * Opened to [addTo] a tape, the grid is picking videos for that tape from the start.
 */
@AssistedInject
internal class VideoGridModel(
  @Assisted addTo: TapeId?,
  private val pager: VideoPager,
  private val repository: TapeRepository,
  shelveVideo: ShelveVideo,
  private val videos: LibraryVideos,
  private val match: VideoMatch,
  taping: PickedTaping,
  notices: ShelfNotices,
  private val leftOff: LeftOffReader,
  private val membership: MembershipRepository,
  labels: TapeLabels,
  private val gates: GateRequests,
  settings: SettingsRepository,
  players: TapePlayerFactory,
) : UiStateViewModel<VideoGridModel.State, VideoGridModel.Event>(
    State(access = pager.paged.value.access, member = membership.standing.value.isMember),
  ) {
  // Reused by the taping card's sleeve, so it asks for the picture already made.
  private var cellPx = SleevePicturePx

  /**
   * Keeps platform types out of the screen.
   */
  val thumbnail: suspend (DeviceVideoId, Int) -> ImageBitmap? = { id, sizePx ->
    cellPx = sizePx
    videos.thumbnail(id, sizePx)
  }

  val leftOffRows = LeftOffRows(facts = leftOff::facts, picture = leftOff::picture)

  override fun onCleared() {
    leftOff.release()
    previewPlayer.close()
  }

  val inCloud: suspend (VideoRef) -> Boolean = videos::inCloud

  /**
   * Reads a pick's picture for the preview sheet without changing the size the taping card asks for.
   */
  val pickPicture: suspend (PreviewPick, Int) -> ImageBitmap? = { pick, sizePx ->
    pick.id?.let { videos.thumbnail(it, sizePx) } ?: leftOff.picture(pick.ref, sizePx)
  }

  private val previewPlayer =
    GridPreviewPlayer(players, viewModelScope, preview = { state.value.preview }, update = ::updatePreview)

  val player: StateFlow<TapePlayer?> = previewPlayer.player

  val previewPosition: StateFlow<Duration> = previewPlayer.position

  // Counts the sheets opened, so the reads for one that closed do not reach the next.
  private var previews = 0

  private val shelfCounted = CompletableDeferred<Unit>()

  /**
   * Returns once the shelf's videos are counted. Videos here before the grid's first frame, as the
   * shelf's picker brought, wait for it, or a guest's room would be worked out from an empty shelf.
   */
  suspend fun awaitShelf() = shelfCounted.await()

  private var tapesByVideo = emptyMap<VideoKey, TapeId>()
  private var heldKeys = emptySet<VideoKey>()
  private val zone = TimeZone.currentSystemDefault()

  private val tapings =
    GridTaping(
      taping,
      notices,
      viewModelScope,
      state,
      ::updateState,
      ::emit,
      pictureOf = { videos.thumbnail(it.id, cellPx) },
      labelOf = labels::picture,
    )
  private val shelving = GridShelving(shelveVideo, viewModelScope, state, ::updateState, ::emit)

  /**
   * Prints on [card] a sleeve picture that was read after the screen built it.
   */
  fun begun(card: TapingCard) {
    updateState { it.copy(card = it.sleeve?.picture?.let(card::pictured) ?: card) }
  }

  init {
    viewModelScope.launch {
      repository.tapes
        .catch { Log.w(it) { "Could not read the shelf, so it is counted as it stands" } }
        .collect { tapes ->
          tapesByVideo = match.soleTapes(tapes).mapValues { it.value.id }
          val shelfVideos = tapes.sumOf { it.parts.size }
          updateState {
            it.copy(onShelf = shelfOf(it.videos), nextSleeve = Sleeve.next(tapes.size), shelfVideos = shelfVideos)
          }
          shelfCounted.complete(Unit)
        }
      // A shelf that cannot be read is counted as it stands, so nothing waits for it for ever.
      shelfCounted.complete(Unit)
    }
    viewModelScope.launch {
      // The settings hold their defaults until they are read, which would draw a sleeve for a member's case.
      val read =
        flow {
          emit(settings.stored())
          emitAll(settings.settings.drop(1))
        }
      combine(membership.standing, read, ::Pair).collect { (standing, stored) ->
        updateState { it.copy(member = standing.isMember, nextCase = stored.newTapeCase(standing::owns)) }
      }
    }
    viewModelScope.launch {
      var shown: List<DeviceVideo>? = null
      pager.paged.collect { paged ->
        updateState { it.copy(phase = paged.phase, slow = paged.slow, access = paged.access) }
        if (paged.videos !== shown) {
          shown = paged.videos
          updateState { it.withVideos(paged.videos, paged.total) }
        }
      }
    }
    pager.start(viewModelScope)
    addTo?.let(::watchTarget)
  }

  fun retry() {
    pager.retry()
  }

  fun leave() {
    pager.leave()
  }

  fun resume() {
    pager.resume()
  }

  fun nearEnd() {
    pager.nearEnd()
  }

  /**
   * Plays the tape a video on the shelf is, and opens the preview sheet for any other video.
   */
  fun open(id: DeviceVideoId) {
    val current = state.value
    if (current.busy) return
    val video = current.videos.firstOrNull { it.id == id } ?: return
    val existing = current.onShelf[id]
    if (existing != null) {
      emit(Event.Play(existing))
      return
    }
    openPreview(listOf(PreviewPick.of(video)), PreviewFrom.Tap)
  }

  fun startSelecting() {
    updateState { it.copy(selecting = true) }
  }

  fun stopSelecting() {
    if (state.value.target != null) {
      emit(Event.Back)
      return
    }
    updateState { it.copy(selecting = false, picked = emptyList(), inCloud = emptySet()) }
  }

  private fun watchTarget(tape: TapeId) {
    updateState { it.copy(selecting = true) }
    viewModelScope.launch {
      repository.tape(tape).catch { Log.w(it) { "Could not read the tape the grid adds to" } }.collect { found ->
        if (found == null) {
          emit(Event.Leave)
        } else {
          heldKeys = found.parts.mapTo(mutableSetOf()) { match.key(it.video) }
          updateState { it.copy(target = AddTarget(found), onTape = onTapeOf(it.videos)) }
        }
      }
    }
  }

  /**
   * Picks or unpicks [id]. A video past the limit is not picked, and a guest's tap on one opens the gate.
   */
  fun toggle(id: DeviceVideoId) {
    val current = state.value
    if (!current.selecting || current.taping != null || current.adding) return
    if (id in current.picked) {
      updateState { it.copy(picked = it.picked - id, inCloud = it.inCloud - id) }
      return
    }
    val video = current.videos.firstOrNull { it.id == id } ?: return
    if (id in current.onTape) return
    if (current.limits.room <= 0) {
      refuseForRoom(current.limits)
      return
    }
    updateState { it.copy(picked = it.picked + id) }
    viewModelScope.launch {
      if (inCloud(video.video)) updateState { if (id in it.picked) it.copy(inCloud = it.inCloud + id) else it }
    }
  }

  private fun refuseForRoom(limits: PickLimits) {
    if (limits.shelfFull) emit(Event.OpenGate(Gate.Shelf))
  }

  /**
   * Opens the system picker for the room left beside the picked. Where nothing more fits it answers
   * as a tap on a video does, since the picker could bring nothing that goes on.
   */
  fun browse() {
    val limits = state.value.limits
    if (limits.room > 0) emit(Event.OpenPicker(limits.room)) else refuseForRoom(limits)
  }

  /**
   * Adds the picks to the tape the grid adds to at once. Without one it opens the preview sheet.
   */
  fun confirm() {
    val current = state.value
    if (current.busy || current.picked.isEmpty()) return
    val videos = current.picked.mapNotNull { id -> current.videos.firstOrNull { it.id == id } }
    if (videos.isEmpty()) return
    val target = current.target
    if (target != null) {
      updateState { it.copy(newLabel = null) }
      tapings.start(videos.map { it.video }, target.tape)
      return
    }
    openPreview(videos.map(PreviewPick::of), PreviewFrom.Selection)
  }

  /**
   * Puts [videos] after the ones picked here, in the order the system gave, all on one tape. The
   * ones that fit go on and the rest are named. [fromShelf] is true for what the shelf's picker
   * brought, which the grid was opened to tape.
   */
  fun browsed(
    videos: List<VideoRef>,
    fromShelf: Boolean = false,
  ) {
    if (fromShelf) tapings.openedForBrowsed = true
    val current = state.value
    if (videos.isEmpty() || current.busy) return
    val picks = current.picked.mapNotNull { id -> current.videos.firstOrNull { it.id == id }?.video }
    val plan = browsedPlan(videos, picks, heldKeys, onto = current.target != null, current.limits, match::key)
    when (plan) {
      BrowsedPlan.Nothing -> Unit
      is BrowsedPlan.One -> previewBrowsed(listOf(plan.video))
      is BrowsedPlan.Add -> addBrowsed(plan.videos)
      BrowsedPlan.ShelfFull -> tapings.end(Event.OpenGate(Gate.Shelf))
      is BrowsedPlan.Over -> updateState { it.copy(overLimit = plan.dialog) }
    }
  }

  fun dismissOverLimit() {
    val over = state.value.overLimit ?: return
    updateState { it.copy(overLimit = null) }
    when (val proceed = over.proceed) {
      is OverLimitProceed.Add -> addBrowsed(proceed.videos)
      is OverLimitProceed.Shelve -> tapings.finishedWith(proceed.tape, proceed.stopped)
      OverLimitProceed.Lost -> tapings.end(Event.AllFailed)
      OverLimitProceed.Nothing -> tapings.leaveIfRefused()
    }
  }

  private fun addBrowsed(videos: List<VideoRef>) {
    val target = state.value.target
    if (target != null) {
      updateState { it.copy(newLabel = null) }
      tapings.start(videos, target.tape)
    } else {
      previewBrowsed(videos)
    }
  }

  private fun previewBrowsed(videos: List<VideoRef>) {
    val listed = state.value.videos
    val picks =
      videos.map { ref ->
        listed.firstOrNull { it.video == ref }?.let(PreviewPick::of) ?: PreviewPick(ref, null, null, null)
      }
    openPreview(picks, PreviewFrom.Browse)
  }

  /**
   * Opens the sheet on [picks], then reads what the grid does not know of each, and which are only in
   * iCloud, before the first one that can play starts.
   */
  private fun openPreview(
    picks: List<PreviewPick>,
    from: PreviewFrom,
  ) {
    val mine = ++previews
    updateState { it.copy(preview = GridPreview(picks, from, sleeve = it.nextSleeve, opened = mine)) }
    viewModelScope.launch {
      val read = picks.map { pick -> read(pick) }.associateBy { it.ref }
      if (mine != previews || state.value.preview == null) return@launch
      updatePreview { preview -> preview.copy(picks = preview.picks.map { read[it.ref] ?: it }) }
      val preview = state.value.preview ?: return@launch
      val first = preview.picks.indexOfFirst { !it.inCloud }.coerceAtLeast(0)
      updatePreview { it.copy(showing = first) }
      previewPlayer.show(first)
    }
  }

  private suspend fun read(pick: PreviewPick): PreviewPick {
    val cloud = inCloud(pick.ref)
    if (pick.id != null) return pick.copy(inCloud = cloud)
    val facts = leftOff.facts(pick.ref)
    return pick.copy(length = facts.length, shotAt = facts.recordedAt, inCloud = cloud)
  }

  private fun updatePreview(change: (GridPreview) -> GridPreview) {
    updateState { state -> state.preview?.let { state.copy(preview = change(it)) } ?: state }
  }

  /**
   * Shows pick [index], at [at] in it, and plays it.
   */
  fun showPick(
    index: Int,
    at: Duration = Duration.ZERO,
  ) {
    val preview = state.value.preview ?: return
    if (index !in preview.picks.indices) return
    if (index == preview.showing && !preview.shown.inCloud) {
      previewPlayer.seek(at)
      return
    }
    updatePreview { it.copy(showing = index, playing = true) }
    previewPlayer.show(index, at)
  }

  fun seekPreview(at: Duration) = previewPlayer.seek(at)

  /**
   * Takes pick [index] off the sheet, and off the picks of a selection. The last pick stays.
   */
  fun removePick(index: Int) {
    val preview = state.value.preview ?: return
    if (preview.picks.size <= 1 || index !in preview.picks.indices) return
    val removed = preview.picks[index]
    val showing =
      when {
        index < preview.showing -> preview.showing - 1
        index == preview.showing -> preview.showing.coerceAtMost(preview.picks.size - 2)
        else -> preview.showing
      }
    updateState { state ->
      val id = removed.id
      state.copy(
        preview = state.preview?.copy(picks = preview.picks - removed, showing = showing),
        picked = if (id == null) state.picked else state.picked - id,
        inCloud = if (id == null) state.inCloud else state.inCloud - id,
      )
    }
    if (index == preview.showing) previewPlayer.show(showing)
  }

  fun setPreviewName(name: String) = updatePreview { it.copy(name = name.take(LabelMakerModel.MaxNameLength)) }

  fun setPreviewSleeve(sleeve: Sleeve) = updatePreview { it.copy(sleeve = sleeve) }

  fun togglePreviewPlay() {
    val preview = state.value.preview ?: return
    if (preview.playing) {
      updatePreview { it.copy(playing = false) }
      previewPlayer.pause()
    } else {
      updatePreview { it.copy(playing = true) }
      previewPlayer.play()
    }
  }

  /**
   * Closes the sheet and leaves the grid as it was, picks and all.
   */
  fun closePreview() {
    if (state.value.preview == null) return
    previews++
    previewPlayer.close()
    updateState { it.copy(preview = null) }
    tapings.leaveIfRefused()
  }

  /**
   * Makes the tape of the sheet's picks with its name and sleeve. The sheet goes first, so the taping
   * flies the pictures from the cells as a tap did.
   */
  fun tapePreview() {
    val preview = state.value.preview ?: return
    previews++
    previewPlayer.close()
    val label = preview.label
    updateState { it.copy(preview = null, newLabel = label) }
    if (preview.picks.size > 1) {
      tapings.start(preview.picks.map { it.ref }, null, label)
      return
    }
    val only = preview.picks.single()
    val reuse = if (preview.reusesTape) TapeReuse.Reuse else TapeReuse.Never
    updateState { it.copy(adding = true, opening = only.id) }
    shelving.shelve(only.ref, reuse, label)
  }

  /**
   * Puts the tape back as it was. Only the taping card's Cancel does that.
   */
  fun cancelTaping() {
    tapings.cancel()
  }

  fun keepBrowsing() {
    tapings.keepBrowsing()
  }

  private fun State.withVideos(
    videos: List<DeviceVideo>,
    total: Int,
  ): State =
    copy(
      videos = videos,
      sections = gridSections(videos, zone, known = sections),
      total = total,
      onShelf = shelfOf(videos),
      onTape = onTapeOf(videos),
      picked = picked.filter { id -> videos.any { it.id == id } },
    )

  private fun onTapeOf(videos: List<DeviceVideo>) = videos.among(heldKeys, match::key)

  private fun shelfOf(videos: List<DeviceVideo>) = videos.tapesAmong(tapesByVideo, match::key)

  fun openGate(gate: Gate) = gates.request(gate)

  @Immutable
  internal data class State(
    val phase: PagePhase = PagePhase.Loading,
    val slow: Boolean = false,
    val access: LibraryAccess = LibraryAccess.Full,
    val videos: List<DeviceVideo> = emptyList(),
    // Kept here so the screen does not sort as it composes.
    val sections: List<GridSection> = emptyList(),
    val total: Int = 0,
    val onShelf: Map<DeviceVideoId, TapeId> = emptyMap(),
    val adding: Boolean = false,
    val opening: DeviceVideoId? = null,
    val nextSleeve: Sleeve = Sleeve.next(0),
    // What a new tape comes in, as AddTape gives it.
    val nextCase: TapeCase = TapeCase.Sleeve,
    val selecting: Boolean = false,
    // In the order they will play.
    val picked: List<DeviceVideoId> = emptyList(),
    val target: AddTarget? = null,
    val onTape: Set<DeviceVideoId> = emptySet(),
    val member: Boolean = false,
    // Every video on every tape: what a guest's shelf counts.
    val shelfVideos: Int = 0,
    val inCloud: Set<DeviceVideoId> = emptySet(),
    val taping: TapingCount? = null,
    val sleeve: TapingCardSleeve? = null,
    val overLimit: OverLimit? = null,
    // Kept so a card drawn again after an Android rotation has the same sleeve.
    val card: TapingCard? = null,
    val preview: GridPreview? = null,
    // The name and sleeve the tape being made was given in the sheet.
    val newLabel: NewLabel? = null,
  ) {
    val busy: Boolean get() = adding || taping != null || preview != null
  }

  internal sealed interface Event {
    data class Play(
      val tape: TapeId,
    ) : Event

    data class Taped(
      val tape: TapeId,
    ) : Event

    /**
     * Says the copies were stopped. The tape stays on the shelf as it is and is not played.
     */
    data class Shelved(
      val tape: TapeId,
    ) : Event

    data object Unreadable : Event

    /**
     * Says nothing was shelved. A grid that leaves for it tells the shelf instead.
     */
    data object AllFailed : Event

    data object Cancelled : Event

    data object Leave : Event

    data class OpenGate(
      val gate: Gate,
    ) : Event

    data class OpenPicker(
      val limit: Int,
    ) : Event

    data object Back : Event
  }

  @AssistedFactory
  @ManualViewModelAssistedFactoryKey
  @ContributesIntoMap(AppScope::class)
  fun interface Factory : ManualViewModelAssistedFactory {
    fun create(addTo: TapeId?): VideoGridModel
  }
}
