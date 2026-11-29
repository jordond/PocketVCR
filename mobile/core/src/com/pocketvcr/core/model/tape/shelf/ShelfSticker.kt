package com.pocketvcr.core.model.tape.shelf

import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.TapeId

/**
 * Picks the newest tape never played for the shelf's "New" sticker. Never a tape whose video is missing.
 */
internal fun stickerOn(
  tapes: List<Tape>,
  missing: Set<TapeId>,
): TapeId? =
  tapes
    .filter { it.id !in missing && it.lastPlayedAt == null }
    .maxByOrNull { it.addedAt }
    ?.id
