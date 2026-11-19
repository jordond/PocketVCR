package com.pocketvcr.core.domain.tape

import com.pocketvcr.core.domain.tape.VideoKey
import com.pocketvcr.core.domain.tape.VideoRef

/** The key of [video], or null for a kept copy, which is one pick's own and never matches another video. */
fun VideoIdentity.matchKey(video: VideoRef): VideoKey? = if (video is VideoRef.Kept) null else key(video)
