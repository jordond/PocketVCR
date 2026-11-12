package app.bekindrewind.core.platform.files

import app.bekindrewind.core.domain.library.DeviceVideo
import app.bekindrewind.core.domain.library.LibraryAccess
import app.bekindrewind.core.domain.library.VideoPage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow

/** A library in memory. [videos] are listed newest first, as given. */
class FakeVideoLibrary(
  var videos: List<DeviceVideo> = emptyList(),
  var access: LibraryAccess = LibraryAccess.Full,
) : VideoLibrary {
  private val changed = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

  /** The offset and size of every [page] call. */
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
