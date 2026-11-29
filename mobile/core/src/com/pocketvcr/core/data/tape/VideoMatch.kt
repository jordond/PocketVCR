package com.pocketvcr.core.data.tape

import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.video.VideoKey
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.video.VideoIdentity
import dev.zacsweers.metro.Inject

@Inject
internal class VideoMatch(
  private val identity: VideoIdentity,
) {
  fun key(video: VideoRef): VideoKey = identity.key(video)

  fun soleTapes(shelf: List<Tape>): Map<VideoKey, Tape> = identity.soleTapes(shelf)
}
