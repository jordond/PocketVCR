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
import com.pocketvcr.core.domain.crash.CannotPlayReports
import com.pocketvcr.core.domain.library.VideoPager
import com.pocketvcr.core.domain.tape.add.LeftOffReader
import com.pocketvcr.core.domain.tape.add.PickedTaping
import com.pocketvcr.core.domain.tape.add.ShelveVideo
import com.pocketvcr.core.domain.tape.sleeve.TapeLabels
import com.pocketvcr.core.ktx.nullOnFailure
import com.pocketvcr.core.model.library.DeviceVideo
import com.pocketvcr.core.model.library.DeviceVideoId
import com.pocketvcr.core.model.library.LibraryAccess
import com.pocketvcr.core.model.library.PagePhase
import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.tape.TapeCase
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.add.NewLabel
import com.pocketvcr.core.model.tape.sleeve.Sleeve
import com.pocketvcr.core.model.tape.video.VideoKey
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.media.TapePlayer
import com.pocketvcr.core.platform.media.TapePlayerFactory
import com.pocketvcr.core.platform.media.VideoProber
import com.pocketvcr.core.platform.media.metadata.RecordedDateReader
import com.pocketvcr.core.platform.media.metadata.recordedAtOrNull
import com.pocketvcr.ui.cannotplay.CannotPlay
import com.pocketvcr.ui.cannotplay.CannotPlayPrompt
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
  settings: SettingsRepository,
  players: TapePlayerFactory,
  prober: VideoProber,
  dates: RecordedDateReader,
  reports: CannotPlayReports,
) : UiStateViewModel<VideoGridModel.State, VideoGridModel.Event>(
    State(access = pager.paged.value.access),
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

  override fun onCleared() {
    leftOff.release()
    previewing.release()
  }

  val inCloud: suspend (VideoRef) -> Boolean = videos::inCloud

  /**
   * Reads a pick's picture for the preview sheet without changing the size the taping card asks for.
   */
  val pickPicture: suspend (PreviewPick, Int) -> ImageBitmap? = { pick, sizePx ->
    pick.id?.let { videos.thumbnail(it, sizePx) } ?: leftOff.picture(pick.ref, sizePx)
  }

  private val shelfRead = CompletableDeferred<Unit>()

  /**
   * Returns once the shelf is read. Videos here before the grid's first frame, as the shelf's picker
   * brought, wait for it, or a video that is a tape already would be taped again.
   */
  suspend fun awaitShelf() = shelfRead.await()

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
  private val prompt =
    CannotPlayPrompt(
      reports,
      viewModelScope,
      shown = { state.value.cannotPlay },
      show = { shown -> updateState { it.copy(cannotPlay = shown) } },
      sent = { emit(Event.ReportSent) },
    )
  private val shelving = GridShelving(shelveVideo, viewModelScope, state, ::updateState, ::emit)
  private val previewing =
    GridPreviewing(
      players,
      viewModelScope,
      state,
      ::updateState,
      ::emit,
      PreviewReaders(
        inCloud = inCloud,
        probe = { nullOnFailure(Log, "Could not probe a pick to preview") { prober.probe(it) } },
        shotAt = dates::recordedAtOrNull,
        facts = leftOff::facts,
      ),
      tapeOf = { tapesByVideo[match.key(it)] },
      shelving,
      tapings,
      prompt,
    )

  /**
   * False where no report can be sent, so the dialog does not offer one.
   */
  val canSendReports: Boolean get() = prompt.canSend

  val player: StateFlow<TapePlayer?> = previewing.player

  val previewPosition: StateFlow<Duration> = previewing.position

  /**
   * Prints on [card] a sleeve picture that was read after the screen built it.
   */
  fun begun(card: TapingCard) {
    updateState { it.copy(card = it.sleeve?.picture?.let(card::pictured) ?: card) }
  }

  init {
    viewModelScope.launch {
      repository.tapes
        .catch { Log.w(it) { "Could not read the shelf, so it is taken as it stands" } }
        .collect { tapes ->
          tapesByVideo = match.soleTapes(tapes).mapValues { it.value.id }
          updateState { it.copy(onShelf = shelfOf(it.videos), nextSleeve = Sleeve.next(tapes.size)) }
          shelfRead.complete(Unit)
        }
      // A shelf that cannot be read is taken as read, so nothing waits for it for ever.
      shelfRead.complete(Unit)
    }
    viewModelScope.launch {
      // The settings hold their defaults until they are read, which would draw a sleeve for a member's case.
      val read =
        flow {
          emit(settings.stored())
          emitAll(settings.settings.drop(1))
        }
      combine(membership.standing, read, ::Pair).collect { (standing, stored) ->
        updateState { it.copy(nextCase = stored.newTapeCase(standing::owns)) }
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
    previewing.openTap(video)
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
   * Picks or unpicks [id].
   */
  fun toggle(id: DeviceVideoId) {
    val current = state.value
    if (!current.selecting || current.taping != null || current.adding) return
    if (id in current.picked) {
      updateState { it.copy(picked = it.picked - id, inCloud = it.inCloud - id) }
      return
    }
    pickNew(id)
  }

  /**
   * Starts selecting with [id] picked first, from a hold on a cell or a tap on its order mark. While
   * selecting it picks [id] if it is not picked yet, and never unpicks, so a drag across the grid only adds.
   */
  fun sweep(id: DeviceVideoId) {
    val current = state.value
    if (current.busy || id in current.picked) return
    if (!current.selecting) startSelecting()
    pickNew(id)
  }

  private fun pickNew(id: DeviceVideoId) {
    val current = state.value
    val video = current.videos.firstOrNull { it.id == id } ?: return
    if (id in current.onTape) return
    updateState { it.copy(picked = it.picked + id) }
    viewModelScope.launch {
      if (inCloud(video.video)) updateState { if (id in it.picked) it.copy(inCloud = it.inCloud + id) else it }
    }
  }

  fun browse() = emit(Event.OpenPicker)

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
    previewing.openSelection(videos)
  }

  /**
   * Puts [videos] after the ones picked here, in the order the system gave, all on one tape.
   * [fromShelf] is true for what the shelf's picker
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
    val plan = browsedPlan(videos, picks, heldKeys, onto = current.target != null, match::key)
    when (plan) {
      BrowsedPlan.Nothing -> Unit
      is BrowsedPlan.One -> previewing.openBrowsed(listOf(plan.video))
      is BrowsedPlan.Add -> addBrowsed(plan.videos)
    }
  }

  private fun addBrowsed(videos: List<VideoRef>) {
    val target = state.value.target
    if (target != null) {
      updateState { it.copy(newLabel = null) }
      tapings.start(videos, target.tape)
    } else {
      previewing.openBrowsed(videos)
    }
  }

  fun showPick(
    index: Int,
    at: Duration = Duration.ZERO,
  ) = previewing.showPick(index, at)

  fun seekPreview(at: Duration) = previewing.seek(at)

  fun removePick(index: Int) = previewing.removePick(index)

  fun setPreviewName(name: String) = previewing.setName(name)

  fun setPreviewSleeve(sleeve: Sleeve) = previewing.setSleeve(sleeve)

  fun togglePreviewPlay() = previewing.togglePlay()

  fun pausePreview() = previewing.pause()

  fun closePreview() = previewing.close()

  fun tapePreview() = previewing.tape()

  /**
   * Puts up the dialog for a video that could not be made into a tape after the sheet let it through.
   */
  fun couldNotRead() {
    prompt.failed(MediaError.Unreadable)
  }

  fun sendCannotPlay() {
    prompt.send()
    previewing.dropUnplayable()
  }

  fun dismissCannotPlay() {
    prompt.dismiss()
    previewing.dropUnplayable()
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
    val inCloud: Set<DeviceVideoId> = emptySet(),
    val taping: TapingCount? = null,
    val sleeve: TapingCardSleeve? = null,
    // Kept so a card drawn again after an Android rotation has the same sleeve.
    val card: TapingCard? = null,
    val preview: GridPreview? = null,
    // The name and sleeve the tape being made was given in the sheet.
    val newLabel: NewLabel? = null,
    val cannotPlay: CannotPlay? = null,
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

    data object ReportSent : Event

    /**
     * Says nothing was shelved. A grid that leaves for it tells the shelf instead.
     */
    data object AllFailed : Event

    data object Cancelled : Event

    data object Leave : Event

    data object OpenPicker : Event

    data object Back : Event
  }

  @AssistedFactory
  @ManualViewModelAssistedFactoryKey
  @ContributesIntoMap(AppScope::class)
  fun interface Factory : ManualViewModelAssistedFactory {
    fun create(addTo: TapeId?): VideoGridModel
  }
}
