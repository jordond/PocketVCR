package com.pocketvcr.core.model.tape

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.model.tape.video.VideoRef
import kotlin.time.Duration
import kotlin.time.Instant

internal data class NewPart(
  val video: VideoRef,
  val sourceLength: Duration,
  val recordedAt: Instant?,
  // Null when the video was not read.
  val displaySize: IntSize? = null,
)
