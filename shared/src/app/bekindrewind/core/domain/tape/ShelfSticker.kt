package app.bekindrewind.core.domain.tape

/** The tape that carries the shelf's "New" sticker: the newest one never played. Never a tape whose video is missing. */
fun stickerOn(
  tapes: List<Tape>,
  missing: Set<TapeId>,
): TapeId? =
  tapes
    .filter { it.id !in missing && it.lastPlayedAt == null }
    .maxByOrNull { it.addedAt }
    ?.id
