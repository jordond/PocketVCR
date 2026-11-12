package app.bekindrewind.core.platform.files

import app.bekindrewind.core.di.AppScope
import app.bekindrewind.core.domain.tape.VideoRef
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides

/**
 * The app's access to a picked video. On Android it ends with the process unless the system is
 * asked to keep it, and a tape on the shelf has to open again after a relaunch. On iOS a
 * video picked without photo library access is a copy in the app's storage, which goes when
 * its tape does.
 */
fun interface VideoAccess {
  /** Asks for access to [video] to outlive the process. It does nothing where access does not lapse. */
  fun keep(video: VideoRef)

  /** Deletes the app's own copy of [video], where it has one. */
  suspend fun forget(video: VideoRef) = Unit

  /** Deletes every copy the app has that is not one of [videos]. */
  suspend fun forgetAllExcept(videos: List<VideoRef>) = Unit

  /** The ones of [videos] that cannot be reached any more. Nothing is opened to find out. */
  suspend fun missing(videos: List<VideoRef>): Set<VideoRef> = emptySet()

  /**
   * Whether the app may read only some of the photo library. A library asset that is missing is
   * then probably one the user has not allowed.
   */
  fun libraryLimited(): Boolean = false

  /** Whether [video] is one the user may have left out of a limited selection, so choosing more could bring it back. */
  fun mayBeOutsideSelection(video: VideoRef): Boolean = false
}

internal expect fun platformVideoAccess(): VideoAccess

@BindingContainer
@ContributesTo(AppScope::class)
internal object VideoAccessModule {
  @Provides
  fun provideVideoAccess(): VideoAccess = platformVideoAccess()
}
