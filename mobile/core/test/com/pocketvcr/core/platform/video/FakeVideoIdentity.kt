package com.pocketvcr.core.platform.video

import com.pocketvcr.core.model.tape.video.VideoKey
import com.pocketvcr.core.model.tape.video.VideoRef

/**
 * Every ref is its own video, except those mapped in [sameAs].
 */
internal class FakeVideoIdentity : VideoIdentity {
  val sameAs = mutableMapOf<VideoRef, VideoRef>()

  override fun key(video: VideoRef): VideoKey = (sameAs[video] ?: video).ownKey()
}
