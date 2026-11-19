package com.pocketvcr.core.platform.files

import com.pocketvcr.core.domain.tape.VideoIdentity
import com.pocketvcr.core.domain.tape.VideoKey
import com.pocketvcr.core.domain.tape.VideoRef

/** Every ref is its own video, except the ones in [sameAs], which are the video they map to. */
class FakeVideoIdentity : VideoIdentity {
  val sameAs = mutableMapOf<VideoRef, VideoRef>()

  override fun key(video: VideoRef): VideoKey = (sameAs[video] ?: video).ownKey()
}
