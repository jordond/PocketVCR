package com.pocketvcr.core.domain.tape

/** Tells whether two refs are one video, where the platform reaches a video by more than one way. */
interface VideoIdentity {
  fun key(video: VideoRef): VideoKey
}
