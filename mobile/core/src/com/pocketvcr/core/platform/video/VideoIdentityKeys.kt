package com.pocketvcr.core.platform.video

import com.pocketvcr.core.model.tape.video.VideoKey
import com.pocketvcr.core.model.tape.video.VideoRef

/**
 * Null for a kept copy, which is one pick's own and never matches another video.
 */
internal fun VideoIdentity.matchKey(video: VideoRef): VideoKey? = if (video is VideoRef.Kept) null else key(video)
