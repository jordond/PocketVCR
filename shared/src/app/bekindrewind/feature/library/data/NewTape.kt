package app.bekindrewind.feature.library.data

import app.bekindrewind.core.domain.tape.Tape
import app.bekindrewind.core.domain.tape.TapeId
import app.bekindrewind.core.domain.tape.VideoRef
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

@OptIn(ExperimentalUuidApi::class)
internal fun newTape(
  video: VideoRef,
  duration: Duration,
  clock: Clock,
): Tape =
  Tape(
    id = TapeId(Uuid.random().toString()),
    name = null,
    video = video,
    duration = duration,
    addedAt = clock.now(),
  )
