package com.pocketvcr.feature.library.data

import com.pocketvcr.core.domain.tape.Sleeve
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.VideoRef
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Instant
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

@OptIn(ExperimentalUuidApi::class)
internal fun newTape(
  video: VideoRef,
  duration: Duration,
  clock: Clock,
  sleeve: Sleeve,
  recordedAt: Instant?,
): Tape =
  Tape(
    id = TapeId(Uuid.random().toString()),
    name = null,
    video = video,
    duration = duration,
    addedAt = clock.now(),
    sleeve = sleeve,
    recordedAt = recordedAt,
  )
