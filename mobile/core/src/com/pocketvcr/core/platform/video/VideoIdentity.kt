package com.pocketvcr.core.platform.video

import com.pocketvcr.core.model.tape.video.VideoKey
import com.pocketvcr.core.model.tape.video.VideoRef

/**
 * A platform may reach one video by more than one way.
 */
internal interface VideoIdentity {
  fun key(video: VideoRef): VideoKey
}
