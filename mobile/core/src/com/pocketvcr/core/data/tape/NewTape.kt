package com.pocketvcr.core.data.tape

import com.pocketvcr.core.model.look.PictureRatio
import com.pocketvcr.core.model.tape.DefaultTapeFrame
import com.pocketvcr.core.model.tape.NewPart
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.TapeCase
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.TapePart
import com.pocketvcr.core.model.tape.sleeve.Sleeve
import kotlin.time.Clock
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

internal fun newTape(
  first: NewPart,
  frame: PictureRatio?,
  clock: Clock,
  sleeve: Sleeve,
  case: TapeCase = TapeCase.Sleeve,
): Tape =
  Tape(
    id = newTapeId(),
    name = null,
    parts = listOf(newPart(first, ready = true)),
    frame = frame ?: DefaultTapeFrame,
    addedAt = clock.now(),
    sleeve = sleeve,
    case = case,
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
