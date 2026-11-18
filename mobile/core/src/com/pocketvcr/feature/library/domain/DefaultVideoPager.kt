package com.pocketvcr.feature.library.domain

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.library.DeviceVideo
import com.pocketvcr.core.domain.library.LibraryAccess
import com.pocketvcr.core.domain.library.PagePhase
import com.pocketvcr.core.domain.library.PagedVideos
import com.pocketvcr.core.domain.library.VideoPager
import com.pocketvcr.core.platform.files.VideoLibrary
import com.pocketvcr.core.platform.files.settledChanges
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

@ContributesBinding(AppScope::class)
@Inject
internal class DefaultVideoPager(
  private val library: VideoLibrary,
) : VideoPager {
  private val state = MutableStateFlow(PagedVideos(access = library.access()))
  override val paged: StateFlow<PagedVideos> = state

  private var scope: CoroutineScope? = null
  private var loading: Job? = null
  private var paging: Job? = null
  private val requestedOffsets = mutableSetOf<Int>()
  private var left = false
  private var generation = 0

  override fun start(scope: CoroutineScope) {
    if (this.scope != null) return
    this.scope = scope
    scope.launch { library.settledChanges().collect { reload() } }
    refresh(count = PageSize, quietly = false)
  }

  override fun retry() = refresh(count = PageSize, quietly = false)

  override fun leave() {
    left = true
  }

  override fun resume() {
    if (loading?.isActive == true) return
    if (!left && library.access() == state.value.access) return
    left = false
    reload()
  }

  override fun nearEnd() {
    val scope = scope ?: return
    val current = state.value
    val offset = current.videos.size
    if (current.phase != PagePhase.Loaded || offset >= current.total || isLoading() || paging?.isActive == true) return
    if (!requestedOffsets.add(offset)) return
    val requestedFor = generation
    paging =
      scope.launch {
        try {
          val page = library.page(offset, PageSize)
          state.update {
            if (generation == requestedFor && it.videos.size == offset) {
              it.copy(videos = (it.videos + page.videos).distinctBy { video -> video.id }, total = page.total)
            } else {
              it
            }
          }
        } catch (cancelled: CancellationException) {
          throw cancelled
        } catch (_: Exception) {
          requestedOffsets -= offset
        }
      }
  }

  private fun isLoading() = loading?.isActive == true

  private fun reload() {
    val current = state.value
    refresh(count = maxOf(current.videos.size, PageSize), quietly = current.phase == PagePhase.Loaded)
  }

  /** Reads [count] videos from the start, a page at a time. [quietly] keeps what is shown until the new videos arrive. */
  private fun refresh(
    count: Int,
    quietly: Boolean,
  ) {
    val scope = scope ?: return
    generation++
    loading?.cancel()
    paging?.cancel()
    requestedOffsets.clear()
    val access = library.access()
    if (!quietly) state.update { it.copy(phase = PagePhase.Loading, slow = false, access = access) }
    loading =
      scope.launch {
        val spinner =
          if (quietly) {
            null
          } else {
            launch {
              delay(SpinnerDelay)
              state.update { it.copy(slow = true) }
            }
          }
        if (access != LibraryAccess.Full && access != LibraryAccess.Limited) {
          state.update { it.copy(phase = PagePhase.Loaded, access = access, videos = emptyList(), total = 0) }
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
          state.update {
            it.copy(
              phase = PagePhase.Loaded,
              access = access,
              videos =
                videos.distinctBy { video ->
                  video.id
                },
              total = total,
            )
          }
        } catch (cancelled: CancellationException) {
          throw cancelled
        } catch (_: Exception) {
          if (!quietly) state.update { it.copy(phase = PagePhase.Failed, access = access) }
        } finally {
          spinner?.cancel()
        }
      }
  }

  companion object {
    val SpinnerDelay = 300.milliseconds
    const val PageSize = 300
  }
}
