package com.pocketvcr.core.platform.media.filmstrip

import com.pocketvcr.core.model.tape.video.VideoRef
import dev.jordond.filmstrip.media.MediaOutput
import dev.jordond.filmstrip.media.MediaSink
import dev.jordond.filmstrip.media.MediaSource

/**
 * Null for a video with no location until the platform is asked for one.
 */
internal fun VideoRef.toMediaSource(): MediaSource? =
  when (this) {
    is VideoRef.File -> MediaSource.ofPath(path)
    is VideoRef.Uri -> MediaSource.ofUri(uri)
    is VideoRef.Kept, is VideoRef.Asset -> null
  }

internal fun MediaSource.toVideoRef(): VideoRef? =
  when (this) {
    is MediaSource.Path -> VideoRef.File(path)
    is MediaSource.Uri -> VideoRef.Uri(uri)
    else -> null
  }

internal fun MediaOutput.toVideoRef(): VideoRef? =
  when (this) {
    is MediaOutput.File -> VideoRef.File(path)
    is MediaOutput.Uri -> VideoRef.Uri(uri)
    is MediaOutput.ObjectUrl, is MediaOutput.Download -> null
  }

internal fun VideoRef.toMediaSink(): MediaSink? =
  when (this) {
    is VideoRef.File -> MediaSink.ofPath(path)
    is VideoRef.Uri -> MediaSink.ofUri(uri)
    is VideoRef.Kept, is VideoRef.Asset -> null
  }
