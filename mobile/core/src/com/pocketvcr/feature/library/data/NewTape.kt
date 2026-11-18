package com.pocketvcr.feature.library.data

import com.pocketvcr.core.domain.look.PictureRatio
import com.pocketvcr.core.domain.tape.DefaultTapeFrame
import com.pocketvcr.core.domain.tape.NewPart
import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.core.domain.tape.Sleeve
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.TapePart
import kotlin.time.Clock
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/** A tape of one video, which is whole and ready as a tape of one always was. A null [frame] is not known yet. */
internal fun newTape(
  first: NewPart,
  frame: PictureRatio?,
  clock: Clock,
  sleeve: Sleeve,
): Tape =
  Tape(
    id = newTapeId(),
    name = null,
    parts = listOf(newPart(first, ready = true)),
    frame = frame ?: DefaultTapeFrame,
    addedAt = clock.now(),
    sleeve = sleeve,
    recordedAt = first.recordedAt,
    frameProvisional = frame == null,
  )

@OptIn(ExperimentalUuidApi::class)
private fun newTapeId(): TapeId = TapeId(Uuid.random().toString())

@OptIn(ExperimentalUuidApi::class)
internal fun newPart(
  draft: NewPart,
  ready: Boolean,
): TapePart =
  TapePart(
    id = PartId(Uuid.random().toString()),
    video = draft.video,
    sourceLength = draft.sourceLength,
    from = null,
    to = null,
    recordedAt = draft.recordedAt,
    ready = ready,
    displaySize = draft.displaySize,
  )
