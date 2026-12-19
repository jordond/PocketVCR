package com.pocketvcr.core.platform.media.copies

import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.video.VideoAccess

/**
 * Gives the stored copy of [video] when the video is gone and its copy is held, and [video] otherwise, so a picture
 * of a part that plays from its copy is made from that copy.
 */
internal suspend fun TapeCopies.readable(
  video: VideoRef,
  access: VideoAccess,
): VideoRef = if (access.missing(listOf(video)).isEmpty()) video else storedFor(video) ?: video
