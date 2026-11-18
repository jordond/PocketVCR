package com.pocketvcr.core.domain.tape

import com.pocketvcr.core.domain.look.PictureRatio
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/** A tape holding [videos] whole, each [length] long, in order. */
fun tape(
  vararg videos: VideoRef,
  id: String = "tape",
  name: String? = null,
  length: Duration = 1.minutes,
  addedAt: Instant = Instant.fromEpochSeconds(0),
  sleeve: Sleeve = Sleeve.Magenta,
  recordedAt: Instant? = null,
  frame: PictureRatio = DefaultTapeFrame,
  lastPlayedAt: Instant? = null,
): Tape =
  Tape(
    id = TapeId(id),
    name = name,
    parts = videos.mapIndexed { index, video -> wholeVideo(PartId("$id-$index"), video, length, recordedAt) },
    frame = frame,
    addedAt = addedAt,
    sleeve = sleeve,
    recordedAt = recordedAt,
    lastPlayedAt = lastPlayedAt,
  )
