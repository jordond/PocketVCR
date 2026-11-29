package com.pocketvcr.testing

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.model.tape.video.VideoInfo
import com.pocketvcr.core.platform.media.ProbeOutcome
import kotlin.time.Duration

internal val FullHd = IntSize(1920, 1080)

/**
 * Builds the probe result for a video [length] long: a 1080p picture at 30 frames a second unless a
 * test says otherwise.
 */
internal fun videoInfo(
  length: Duration,
  size: IntSize = FullHd,
  frameRate: Float? = 30f,
): VideoInfo = VideoInfo(length, size, frameRate)

/**
 * A probe's answer for a video that plays, read as [videoInfo] reads it.
 */
internal fun playable(
  length: Duration,
  size: IntSize = FullHd,
  frameRate: Float? = 30f,
): ProbeOutcome.Playable = ProbeOutcome.Playable(videoInfo(length, size, frameRate))
