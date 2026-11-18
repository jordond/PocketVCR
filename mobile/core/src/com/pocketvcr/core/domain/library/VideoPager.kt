package com.pocketvcr.core.domain.library

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow

enum class PagePhase { Loading, Loaded, Failed }

/** The device's videos as far as they have been paged in, newest first. */
@Immutable
data class PagedVideos(
  val phase: PagePhase = PagePhase.Loading,
  /** Loading has gone on long enough to say so. */
  val slow: Boolean = false,
  val access: LibraryAccess = LibraryAccess.Full,
  val videos: List<DeviceVideo> = emptyList(),
  /** How many videos the library holds, of which [videos] are the first. */
  val total: Int = 0,
)

/** Pages the device's videos in, and reads them again when the library changes. One is made for each holder. */
interface VideoPager {
  val paged: StateFlow<PagedVideos>

  /** Begins loading, and keeps what is loaded current, in [scope]. */
  fun start(scope: CoroutineScope)

  fun retry()

  /** The last rows are close to being scrolled into view. */
  fun nearEnd()

  /** The screen went out of view, so what it shows may be stale when it returns. */
  fun leave()

  /** The screen came back to the front, where access or the videos may have changed. */
  fun resume()
}
