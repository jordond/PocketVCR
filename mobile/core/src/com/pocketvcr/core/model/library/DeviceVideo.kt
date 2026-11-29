package com.pocketvcr.core.model.library

import com.pocketvcr.core.model.tape.video.VideoRef
import kotlin.jvm.JvmInline
import kotlin.time.Duration
import kotlin.time.Instant

@JvmInline
internal value class DeviceVideoId(
  val value: String,
)

internal data class DeviceVideo(
  val id: DeviceVideoId,
  val video: VideoRef,
  val duration: Duration,
  val recordedAt: Instant?,
)

internal data class VideoPage(
  val videos: List<DeviceVideo>,
  val total: Int,
)
