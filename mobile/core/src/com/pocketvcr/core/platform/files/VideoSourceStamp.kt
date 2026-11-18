package com.pocketvcr.core.platform.files

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.di.IoDispatcher
import com.pocketvcr.core.domain.tape.VideoRef
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineDispatcher

/**
 * What the platform can tell cheaply of a video's bytes without reading them, such as the size and
 * the time it was last modified, so that an edit in place is not taken for the video it was.
 */
fun interface VideoSourceStamp {
  /**
   * Null when the video cannot be reached now (gone, or the provider failed), which is not the
   * same as a platform with nothing to tell it by: that is [Unstamped], always, so a copy's name
   * does not change from one run to the next. Two calls on an unchanged video are equal.
   */
  suspend fun of(video: VideoRef): String?
}

/** What a video is stamped with where the platform has nothing cheap to tell it by. */
const val Unstamped = "-"

internal expect fun platformVideoSourceStamp(io: CoroutineDispatcher): VideoSourceStamp

@BindingContainer
@ContributesTo(AppScope::class)
internal object VideoSourceStampModule {
  @Provides
  @SingleIn(AppScope::class)
  fun provideVideoSourceStamp(
    @IoDispatcher io: CoroutineDispatcher,
  ): VideoSourceStamp = platformVideoSourceStamp(io)
}
