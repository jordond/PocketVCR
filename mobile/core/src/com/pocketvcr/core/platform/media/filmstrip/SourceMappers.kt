package com.pocketvcr.core.platform.media.filmstrip

import com.pocketvcr.core.model.tape.video.VideoRef
import dev.jordond.filmstrip.media.MediaSink
import dev.jordond.filmstrip.media.MediaSource

/**
 * Null for a video with no location until the platform is asked for one.
 */
internal fun VideoRef.toMediaSource(): MediaSource? =
  when (this) {
    is VideoRef.File -> MediaSource.of(path)
    is VideoRef.Uri -> MediaSource.ofUri(uri)
    is VideoRef.Kept, is VideoRef.Asset -> null
  }

internal fun MediaSource.toVideoRef(): VideoRef? =
  when (this) {
    is MediaSource.Path -> VideoRef.File(path)
    is MediaSource.Uri -> VideoRef.Uri(uri)
    else -> null
  }

internal fun MediaSink.toVideoRef(): VideoRef? =
  when (this) {
    is MediaSink.Path -> VideoRef.File(path)
    is MediaSink.Uri -> VideoRef.Uri(uri)
    else -> null
  }

internal fun VideoRef.toMediaSink(): MediaSink? =
  when (this) {
    is VideoRef.File -> MediaSink.of(path)
    is VideoRef.Uri -> MediaSink.ofUri(uri)
    is VideoRef.Kept, is VideoRef.Asset -> null
  }
