package com.pocketvcr.feature.library.ui.grid

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.library.DeviceVideo
import com.pocketvcr.core.domain.library.DeviceVideoId
import com.pocketvcr.core.domain.library.LibraryAccess
import com.pocketvcr.core.domain.membership.Gate
import com.pocketvcr.core.domain.tape.AddTape
import com.pocketvcr.core.domain.tape.AddTapeOutcome
import com.pocketvcr.core.domain.tape.Sleeve
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.TapeRepository
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.platform.files.VideoDownloads
import com.pocketvcr.core.platform.files.VideoIdentity
import com.pocketvcr.core.platform.files.VideoKey
import com.pocketvcr.core.platform.files.VideoLibrary
import com.pocketvcr.core.platform.files.settledChanges
import com.pocketvcr.core.platform.media.DeviceThumbnails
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
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlin.time.Duration.Companion.milliseconds

/** The video grid (screens.md section 4): the device's videos, paged, and the way from one to a tape. */
@Inject
@ContributesIntoMap(AppScope::class, binding<ViewModel>())
@ViewModelKey
internal class VideoGridModel(
  private val library: VideoLibrary,
  private val repository: TapeRepository,
  private val addTape: AddTape,
  thumbnails: DeviceThumbnails,
  private val identity: VideoIdentity,
  downloads: VideoDownloads,
) : UiStateViewModel<VideoGridModel.State, VideoGridModel.Event>(State(access = library.access())) {
  /** Cells ask for their picture through this, so the screen never holds a platform type. */
  val thumbnail: suspend (DeviceVideoId, Int) -> ImageBitmap? = thumbnails::thumbnail

  /** Whether a video is only in iCloud, asked by the cell like the thumbnail. A failure counts as on the device. */
  val inCloud: suspend (VideoRef) -> Boolean = { video ->
    try {
      downloads.pending(video) != null
    } catch (cancelled: CancellationException) {
      throw cancelled
    } catch (_: Exception) {
      false
    }
  }

  private var loading: Job? = null
  private var paging: Job? = null
  private val requestedOffsets = mutableSetOf<Int>()
  private var tapesByVideo = emptyMap<VideoKey, TapeId>()
  private var left = false
  private var generation = 0
  private val zone = TimeZone.currentSystemDefault()

  init {
    viewModelScope.launch {
      repository.tapes
        .catch { }
        .collect { tapes ->
          tapesByVideo = tapes.associate { identity.key(it.video) to it.id }
          updateState { it.copy(onShelf = shelfOf(it.videos), nextSleeve = Sleeve.next(tapes.size)) }
        }
    }
    viewModelScope.launch { library.settledChanges().collect { reload() } }
    refresh(count = PageSize, quietly = false)
  }

  fun retry() = refresh(count = PageSize, quietly = false)

  /** The screen went out of view, so what it shows may be stale when it returns. */
  fun leave() {
    left = true
  }

  /** The grid came back to the front, where access or the videos may have changed. */
  fun resume() {
    if (loading?.isActive == true) return
    if (!left && library.access() == state.value.access) return
    left = false
    reload()
  }

  fun nearEnd() {
    val state = state.value
    val offset = state.videos.size
    if (state.phase != Phase.Loaded || offset >= state.total || isLoading() || paging?.isActive == true) return
    if (!requestedOffsets.add(offset)) return
    val requestedFor = generation
    paging =
      viewModelScope.launch {
        try {
          val page = library.page(offset, PageSize)
          val continues = { list: State -> generation == requestedFor && list.videos.size == offset }
          updateState {
            if (continues(it)) it.withVideos(it.videos + page.videos, page.total) else it
          }
        } catch (cancelled: CancellationException) {
          throw cancelled
        } catch (_: Exception) {
          requestedOffsets -= offset
        }
      }
  }

  private fun isLoading() = loading?.isActive == true

  /**
   * Plays the tape that is already on the shelf for the video, or makes one. It is true when
   * a tape is being made, which is when the screen starts taping the video.
   */
  fun open(id: DeviceVideoId): Boolean {
    val state = state.value
    if (state.adding) return false
    val video = state.videos.firstOrNull { it.id == id } ?: return false
    val existing = state.onShelf[id]
    if (existing != null) {
      emit(Event.Play(existing, PlayerEntry.FromShelf))
      return false
    }
    updateState { it.copy(adding = true, opening = id) }
    addAndPlay(video.video)
    return true
  }

  /** A video chosen with the system picker takes the same way as one chosen here. */
  fun add(video: VideoRef) {
    if (state.value.adding) return
    updateState { it.copy(adding = true) }
    addAndPlay(video)
  }

  private fun addAndPlay(video: VideoRef) {
    viewModelScope.launch {
      val event =
        try {
          when (val outcome = addTape(video)) {
            is AddTapeOutcome.Added -> Event.Taped(outcome.tape.id)
            is AddTapeOutcome.Existing -> Event.Play(outcome.tape.id, PlayerEntry.FromShelf)
            AddTapeOutcome.Unreadable -> Event.Unreadable
            AddTapeOutcome.ShelfFull -> Event.OpenGate(Gate.Shelf)
          }
        } finally {
          updateState { it.copy(adding = false, opening = null) }
        }
      emit(event)
    }
  }

  private fun reload() {
    val state = state.value
    refresh(count = maxOf(state.videos.size, PageSize), quietly = state.phase == Phase.Loaded)
  }

  /** Reads [count] videos from the start, a page at a time. [quietly] keeps what is shown until the new videos arrive. */
  private fun refresh(
    count: Int,
    quietly: Boolean,
  ) {
    generation++
    loading?.cancel()
    paging?.cancel()
    requestedOffsets.clear()
    val access = library.access()
    if (!quietly) updateState { it.copy(phase = Phase.Loading, slow = false, access = access) }
    loading =
      viewModelScope.launch {
        val spinner =
          if (quietly) {
            null
          } else {
            launch {
              delay(SpinnerDelay)
              updateState { it.copy(slow = true) }
            }
          }
        if (access != LibraryAccess.Full && access != LibraryAccess.Limited) {
          updateState { it.copy(phase = Phase.Loaded, access = access).withVideos(emptyList(), 0) }
          spinner?.cancel()
          return@launch
        }
        try {
          val videos = mutableListOf<DeviceVideo>()
          var total: Int
          do {
            val page = library.page(videos.size, PageSize)
            videos += page.videos
            total = page.total
          } while (page.videos.isNotEmpty() && videos.size < minOf(count, total))
          updateState { it.copy(phase = Phase.Loaded, access = access).withVideos(videos, total) }
        } catch (cancelled: CancellationException) {
          throw cancelled
        } catch (_: Exception) {
          if (!quietly) updateState { it.copy(phase = Phase.Failed, access = access) }
        } finally {
          spinner?.cancel()
        }
      }
  }

  private fun State.withVideos(
    videos: List<DeviceVideo>,
    total: Int,
  ): State {
    val distinct = videos.distinctBy { it.id }
    return copy(
      videos = distinct,
      sections = gridSections(distinct, zone, known = sections),
      total = total,
      onShelf = shelfOf(distinct),
    )
  }

  private fun shelfOf(videos: List<DeviceVideo>): Map<DeviceVideoId, TapeId> =
    videos.mapNotNull { video -> tapesByVideo[identity.key(video.video)]?.let { video.id to it } }.toMap()

  internal enum class Phase { Loading, Loaded, Failed }

  @Immutable
  internal data class State(
    val phase: Phase = Phase.Loading,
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
  ) {
    val content: VideoGridContent
      get() =
        when {
          phase == Phase.Failed -> VideoGridContent.Failed
          phase == Phase.Loading -> if (slow) VideoGridContent.Spinner else VideoGridContent.Blank
          access == LibraryAccess.None || access == LibraryAccess.PickerOnly -> VideoGridContent.Refused
          videos.isEmpty() -> VideoGridContent.Empty
          else -> VideoGridContent.Videos
        }

    val showsSharedRow: Boolean
      get() =
        access == LibraryAccess.Limited &&
          (content == VideoGridContent.Videos || content == VideoGridContent.Empty)
  }

  internal sealed interface Event {
    data class Play(
      val tape: TapeId,
      val entry: PlayerEntry,
    ) : Event

    /** A tape was made for the video, and goes onto the shelf before it plays. */
    data class Taped(
      val tape: TapeId,
    ) : Event

    data object Unreadable : Event

    data class OpenGate(
      val gate: Gate,
    ) : Event
  }

  companion object {
    val SpinnerDelay = 300.milliseconds
    const val PageSize = 300
  }
}
