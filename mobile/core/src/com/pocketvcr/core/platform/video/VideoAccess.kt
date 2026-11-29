package com.pocketvcr.core.platform.video

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.di.IoDispatcher
import com.pocketvcr.core.model.tape.video.VideoRef
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineDispatcher

/**
 * Keeps picked videos reachable. On Android access ends with the process unless the system is asked to
 * keep it. On iOS a video picked without library access is a copy in app storage, which goes with its tape.
 */
internal fun interface VideoAccess {
  /**
   * Does nothing where access does not lapse.
   */
  fun keep(video: VideoRef)

  /**
   * Deletes the app's own copy of [video], where it has one. The user's video itself is never deleted.
   */
  suspend fun forget(video: VideoRef) = Unit

  /**
   * Deletes every copy the app has that is not one of [videos]. Only the app's own copies may go.
   */
  suspend fun forgetAllExcept(videos: List<VideoRef>) = Unit

  /**
   * Opens nothing to find out.
   */
  suspend fun missing(videos: List<VideoRef>): Set<VideoRef> = emptySet()

  /**
   * When true, a missing library asset is probably one the user has not allowed.
   */
  fun libraryLimited(): Boolean = false

  /**
   * True when choosing more photos could bring [video] back.
   */
  fun mayBeOutsideSelection(video: VideoRef): Boolean = false
}

internal expect fun platformVideoAccess(io: CoroutineDispatcher): VideoAccess

@BindingContainer
@ContributesTo(AppScope::class)
internal object VideoAccessBindings {
  @Provides
  @SingleIn(AppScope::class)
  fun provideVideoAccess(
    @IoDispatcher io: CoroutineDispatcher,
  ): VideoAccess = platformVideoAccess(io)
}
