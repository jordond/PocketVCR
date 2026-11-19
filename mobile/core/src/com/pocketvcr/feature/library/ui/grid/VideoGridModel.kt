package com.pocketvcr.feature.library.ui.grid

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.library.DeviceVideo
import com.pocketvcr.core.domain.library.DeviceVideoId
import com.pocketvcr.core.domain.library.LibraryAccess
import com.pocketvcr.core.domain.library.PagePhase
import com.pocketvcr.core.domain.library.VideoPager
import com.pocketvcr.core.domain.membership.Gate
import com.pocketvcr.core.domain.membership.MembershipRepository
import com.pocketvcr.core.domain.tape.LeftOffReader
import com.pocketvcr.core.domain.tape.PickedTaping
import com.pocketvcr.core.domain.tape.ShelfNotices
import com.pocketvcr.core.domain.tape.ShelveVideo
import com.pocketvcr.core.domain.tape.Sleeve
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.TapeLabels
import com.pocketvcr.core.domain.tape.TapeRepository
import com.pocketvcr.core.domain.tape.TapeReuse
import com.pocketvcr.core.domain.tape.VideoIdentity
import com.pocketvcr.core.domain.tape.VideoKey
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.domain.tape.soleTapes
import com.pocketvcr.core.platform.files.VideoDownloads
import com.pocketvcr.core.platform.media.DeviceThumbnails
import com.pocketvcr.feature.library.ui.grid.components.LeftOffRows
import com.pocketvcr.ui.components.taping.TapingCount
import dev.stateholder.extensions.viewmodel.UiStateViewModel
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone

/** The size the taping card's sleeve asks its picture at when no cell has asked for one. */
private const val SleevePicturePx = 512

/** The video grid (screens.md section 4): the device's videos, paged, and the way from one to a tape. */
@Inject
@ContributesIntoMap(AppScope::class, binding<ViewModel>())
@ViewModelKey
internal class VideoGridModel(
  private val pager: VideoPager,
  private val repository: TapeRepository,
  private val shelveVideo: ShelveVideo,
  thumbnails: DeviceThumbnails,
  private val identity: VideoIdentity,
  private val downloads: VideoDownloads,
  taping: PickedTaping,
  notices: ShelfNotices,
  /** What the dialog for the videos left off shows of each. It is the dialog's, so it goes with this Model. */
  private val leftOff: LeftOffReader,
  private val membership: MembershipRepository,
  labels: TapeLabels,
) : UiStateViewModel<VideoGridModel.State, VideoGridModel.Event>(
    State(access = pager.paged.value.access, member = membership.standing.value.isMember),
  ) {
  /** The size the cells last asked their pictures at, so the taping card's sleeve asks for the one already made. */
  private var cellPx = SleevePicturePx

  /** Cells ask for their picture through this, so the screen never holds a platform type. */
  val thumbnail: suspend (DeviceVideoId, Int) -> ImageBitmap? = { id, sizePx ->
    cellPx = sizePx
    thumbnails.thumbnail(id, sizePx)
  }

  /** What the rows of the dialog for the videos left off read, asked by each row like the thumbnail. */
  val leftOffRows = LeftOffRows(facts = leftOff::facts, picture = leftOff::picture)

  override fun onCleared() {
    leftOff.release()
  }

  /** Whether a video is only in iCloud, asked by the cell like the thumbnail. */
  val inCloud: suspend (VideoRef) -> Boolean = downloads::isPending

  private val shelfCounted = CompletableDeferred<Unit>()

  /**
   * Returns once the shelf's videos are counted. Videos that are here before the grid's first
   * frame, as the ones the shelf's picker brought are, wait for it, or a guest's room would be
   * worked out from an empty shelf.
   */
  suspend fun awaitShelf() = shelfCounted.await()

  private var tapesByVideo = emptyMap<VideoKey, TapeId>()
  private var heldKeys = emptySet<VideoKey>()
  private var targetId: TapeId? = null
  private val zone = TimeZone.currentSystemDefault()

  private val tapings =
    GridTaping(
      taping,
      notices,
      viewModelScope,
      state,
      ::updateState,
      ::emit,
      pictureOf = { thumbnails.thumbnail(it.id, cellPx) },
      labelOf = labels::picture,
    )

  /** What the taping card needs to be drawn again when its screen is made anew, as it is by a rotation on Android. */
  val card: TapingCard?
    get() = tapings.card

  fun begun(card: TapingCard) = tapings.begun(card)

  init {
    viewModelScope.launch {
      repository.tapes
        .catch { }
        .collect { tapes ->
          tapesByVideo = identity.soleTapes(tapes).mapValues { it.value.id }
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
      membership.standing.collect { standing ->
        updateState { it.copy(member = standing.isMember) }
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
  }

  fun retry() = pager.retry()

  /** The screen went out of view, so what it shows may be stale when it returns. */
  fun leave() = pager.leave()

  /** The grid came back to the front, where access or the videos may have changed. */
  fun resume() = pager.resume()

  fun nearEnd() = pager.nearEnd()

  /**
   * Plays the tape that is already on the shelf for the video, or makes one. It is true when
   * a tape is being made, which is when the screen starts taping the video.
   */
  fun open(id: DeviceVideoId): Boolean {
    val state = state.value
    if (state.adding || state.taping != null) return false
    val video = state.videos.firstOrNull { it.id == id } ?: return false
    val existing = state.onShelf[id]
    if (existing != null) {
      emit(Event.Play(existing))
      return false
    }
    updateState { it.copy(adding = true, opening = id) }
    shelveOne(video.video)
    return true
  }

  /** A video chosen with the system picker takes the same way as one chosen here. */
  fun add(video: VideoRef) {
    if (state.value.adding) return
    updateState { it.copy(adding = true) }
    shelveOne(video)
  }

  fun startSelecting() {
    updateState { it.copy(selecting = true) }
  }

  fun stopSelecting() {
    updateState { it.copy(selecting = false, picked = emptyList(), inCloud = emptySet()) }
  }

  /** The grid was opened to add videos to [tape], so it is selecting from the start. */
  fun addTo(tape: TapeId?) {
    if (tape == null || tape == targetId) return
    targetId = tape
    updateState { it.copy(selecting = true) }
    viewModelScope.launch {
      repository.tape(tape).catch { }.collect { found ->
        if (found == null) {
          emit(Event.Leave)
        } else {
          heldKeys = found.parts.mapTo(mutableSetOf()) { identity.key(it.video) }
          updateState { it.copy(target = AddTarget(found), onTape = onTapeOf(it.videos)) }
        }
      }
    }
  }

  /** Picks or unpicks a video. A video past the limit is not picked, and a guest's tap on one opens the gate. */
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

  /** Nothing more fits, which the bar says of a full tape and the gate answers on a guest's full shelf. */
  private fun refuseForRoom(limits: PickLimits) {
    if (limits.shelfFull) emit(Event.OpenGate(Gate.Shelf))
  }

  /**
   * "Browse": how many videos the system picker is asked for, which is the room left beside the
   * picked. It is null where nothing more fits, which is answered as a tap on a video is, since a
   * picker opened there could bring nothing that goes on.
   */
  fun browse(): Int? {
    val limits = state.value.limits
    if (limits.room > 0) return limits.room
    refuseForRoom(limits)
    return null
  }

  /**
   * Acts on the bar's button. True when a tape is being made or added to, which is when the screen
   * starts the taping. A selection always makes a new tape, also of a video that is a tape
   * already, and one video is made as it is from a cell.
   */
  fun confirm(): Boolean {
    val current = state.value
    if (current.adding || current.taping != null || current.picked.isEmpty()) return false
    val videos = current.picked.mapNotNull { id -> current.videos.firstOrNull { it.id == id } }
    if (current.target == null && videos.size == 1) {
      // A selection always makes a tape, also of a video that is a tape already.
      val only = videos.single()
      updateState { it.copy(adding = true, opening = only.id) }
      shelveOne(only.video, TapeReuse.Never)
      return true
    }
    tapings.start(videos.map { it.video }, current.target?.tape)
    return true
  }

  /**
   * What the system picker brought. The videos go after the ones picked here, in the order the
   * system gives, all on one tape; the ones that fit go on and the rest are named. True when
   * a taping of several starts, now or when the dialog that names the rest is closed. [fromShelf]
   * is true for the videos the shelf's picker brought, which the grid was opened to tape.
   */
  fun browsed(
    videos: List<VideoRef>,
    fromShelf: Boolean = false,
  ): Boolean {
    if (fromShelf) tapings.openedForBrowsed = true
    val current = state.value
    if (videos.isEmpty() || current.adding || current.taping != null) return false
    val picks = current.picked.mapNotNull { id -> current.videos.firstOrNull { it.id == id }?.video }
    val plan = browsedPlan(videos, picks, heldKeys, onto = current.target != null, current.limits, identity::key)
    when (plan) {
      BrowsedPlan.Nothing -> Unit
      is BrowsedPlan.One -> add(plan.video)
      is BrowsedPlan.Add -> tapings.start(plan.videos, current.target?.tape)
      BrowsedPlan.ShelfFull -> tapings.end(Event.OpenGate(Gate.Shelf))
      is BrowsedPlan.Over -> updateState { it.copy(overLimit = plan.dialog) }
    }
    return plan is BrowsedPlan.Add || (plan is BrowsedPlan.Over && plan.dialog.fit > 0)
  }

  /** The dialog was closed: what fitted goes on. */
  fun dismissOverLimit() {
    val over = state.value.overLimit ?: return
    updateState { it.copy(overLimit = null) }
    when (val proceed = over.proceed) {
      is Proceed.Add -> tapings.start(proceed.videos, state.value.target?.tape)
      is Proceed.Shelve -> tapings.finishedWith(proceed.tape, proceed.stopped)
      Proceed.Lost -> tapings.end(Event.AllFailed)
      Proceed.Nothing -> tapings.leaveIfRefused()
    }
  }

  /** Cancel on the taping card, the one Cancel that puts the tape back as it was. */
  fun cancelTaping() = tapings.cancel()

  /** The work goes on without the card, and the tape is on the shelf already. */
  fun keepBrowsing() = tapings.keepBrowsing()

  private fun shelveOne(
    video: VideoRef,
    reuse: TapeReuse = TapeReuse.Reuse,
  ) {
    viewModelScope.launch {
      val event =
        try {
          shelveVideo(video, reuse).event
        } finally {
          updateState { it.copy(adding = false, opening = null) }
        }
      emit(event)
    }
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

  private fun onTapeOf(videos: List<DeviceVideo>) = videos.among(heldKeys, identity::key)

  private fun shelfOf(videos: List<DeviceVideo>) = videos.tapesAmong(tapesByVideo, identity::key)

  @Immutable
  internal data class State(
    val phase: PagePhase = PagePhase.Loading,
    /** Loading has gone on long enough to say so. */
    val slow: Boolean = false,
    val access: LibraryAccess = LibraryAccess.Full,
    /** Newest first, as many as have been paged in. */
    val videos: List<DeviceVideo> = emptyList(),
    /** [videos] under their month headings. It is kept here so that the screen does not sort them as it composes. */
    val sections: List<GridSection> = emptyList(),
    /** How many videos the library holds, of which [videos] are the first. */
    val total: Int = 0,
    /** The videos that are already tapes, and the tape each is. */
    val onShelf: Map<DeviceVideoId, TapeId> = emptyMap(),
    /** A tape is being made, from a cell or from the picker. */
    val adding: Boolean = false,
    /** The cell's video, when the tape is being made from one. Its picture is away, on the sleeve. */
    val opening: DeviceVideoId? = null,
    /** The sleeve the next tape gets, for the sleeve that is printed before the tape is made. */
    val nextSleeve: Sleeve = Sleeve.next(0),
    /** Videos are being picked for a tape, and a tap picks and does not play. */
    val selecting: Boolean = false,
    /** The videos picked, in the order they will play. */
    val picked: List<DeviceVideoId> = emptyList(),
    /** The tape the videos are added to, when the grid was opened for that. */
    val target: AddTarget? = null,
    /** The videos that are on [target] already, which cannot be picked again. */
    val onTape: Set<DeviceVideoId> = emptySet(),
    /** A member's shelf has no limit. */
    val member: Boolean = false,
    /** Every video on every tape, which is what a guest's shelf counts. */
    val shelfVideos: Int = 0,
    /** The picked videos that are only in iCloud. */
    val inCloud: Set<DeviceVideoId> = emptySet(),
    /** Several videos are being taped, which the card shows. */
    val taping: TapingCount? = null,
    /** What the sleeve on that card is printed from. */
    val sleeve: TapingSleeve? = null,
    /** The system picker brought more than fits. */
    val overLimit: OverLimit? = null,
  )

  internal sealed interface Event {
    data class Play(
      val tape: TapeId,
    ) : Event

    /** A tape was made for the video, and goes onto the shelf. */
    data class Taped(
      val tape: TapeId,
    ) : Event

    /**
     * The copies of a new tape were stopped, by the system or by the cover's Cancel. The tape is on
     * the shelf as it is, with its videos, and is not played.
     */
    data class Shelved(
      val tape: TapeId,
    ) : Event

    data object Unreadable : Event

    /** None of the videos could be played, so nothing was shelved. A grid that leaves for it tells the shelf instead. */
    data object AllFailed : Event

    /** The user cancelled and the tape is as it was. */
    data object Cancelled : Event

    /**
     * The grid closes back to where it was opened from: the tape it was opened for is gone or has
     * its videos, or the taping of what the shelf's picker brought ended with no tape to play
     * where the library cannot be listed.
     */
    data object Leave : Event

    data class OpenGate(
      val gate: Gate,
    ) : Event
  }
}
