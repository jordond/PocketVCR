package com.pocketvcr.core.platform.library

import com.pocketvcr.core.model.library.DeviceVideo
import com.pocketvcr.core.model.library.LibraryAccess
import com.pocketvcr.core.model.library.VideoPage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow

/**
 * [videos] are listed as given, taken as newest first.
 */
internal class FakeVideoLibrary(
  var videos: List<DeviceVideo> = emptyList(),
  var access: LibraryAccess = LibraryAccess.Full,
) : VideoLibrary {
  private val changed = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

  /**
   * Offset and size of each [page] call.
   */
  val requests = mutableListOf<Pair<Int, Int>>()

  override fun access(): LibraryAccess = access

  override val changes: Flow<Unit> = changed

  suspend fun change() = changed.emit(Unit)

  override suspend fun page(
    offset: Int,
    size: Int,
  ): VideoPage {
    requests += offset to size
    return VideoPage(videos.drop(offset).take(size), videos.size)
  }
}
