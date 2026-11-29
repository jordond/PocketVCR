package com.pocketvcr.core.platform.media.filmstrip

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.model.tape.video.VideoRef
import dev.jordond.filmstrip.media.MediaSource
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides

internal fun interface VideoSourceResolver {
  /**
   * Null when the video cannot be reached any more.
   */
  suspend fun resolve(video: VideoRef): MediaSource?
}

internal val DirectVideoSourceResolver = VideoSourceResolver { it.toMediaSource() }

internal expect fun platformVideoSourceResolver(): VideoSourceResolver

@BindingContainer
@ContributesTo(AppScope::class)
internal object VideoSourceResolverBindings {
  @Provides
  fun provideVideoSourceResolver(): VideoSourceResolver = platformVideoSourceResolver()
}
