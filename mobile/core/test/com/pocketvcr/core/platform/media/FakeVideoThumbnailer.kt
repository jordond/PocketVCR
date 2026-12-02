package com.pocketvcr.core.platform.media

import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.tape.PictureTurn
import com.pocketvcr.core.model.tape.video.VideoRef
import kotlin.time.Duration

internal class FakeVideoThumbnailer(
  var outcome: ThumbnailOutcome = ThumbnailOutcome.Failed(MediaError.Unreadable),
) : VideoThumbnailer {
  data class Request(
    val video: VideoRef,
    val at: Duration,
    val heightPx: Int,
  )

  val requests = mutableListOf<Request>()

  override suspend fun thumbnail(
    video: VideoRef,
    at: Duration,
    heightPx: Int,
    turn: PictureTurn,
  ): ThumbnailOutcome {
    requests += Request(video, at, heightPx)
    return outcome
  }
}
