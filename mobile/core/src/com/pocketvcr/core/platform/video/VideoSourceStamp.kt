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
 * Cheap facts of a video's bytes, such as size and modified time, so an edit in place is not taken for the old video.
 */
internal fun interface VideoSourceStamp {
  /**
   * Gives null when the video cannot be reached now, which differs from a platform with nothing to tell
   * it by: that is always [Unstamped], so a copy's name does not change between runs. Two calls on an
   * unchanged video are equal.
   */
  suspend fun of(video: VideoRef): String?
}

internal const val Unstamped = "-"

internal expect fun platformVideoSourceStamp(io: CoroutineDispatcher): VideoSourceStamp

@BindingContainer
@ContributesTo(AppScope::class)
internal object VideoSourceStampBindings {
  @Provides
  @SingleIn(AppScope::class)
  fun provideVideoSourceStamp(
    @IoDispatcher io: CoroutineDispatcher,
  ): VideoSourceStamp = platformVideoSourceStamp(io)
}
