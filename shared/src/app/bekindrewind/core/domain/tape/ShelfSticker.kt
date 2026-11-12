package app.bekindrewind.core.domain.tape

/** The stickers a sleeve can carry. */
enum class ShelfSticker { New, BeKindRewind }

/** The one sticker the shelf shows, and the tape it is on. Never on a tape whose video is missing. */
fun stickerOn(
  tapes: List<Tape>,
  missing: Set<TapeId>,
): Pair<TapeId, ShelfSticker>? {
  val present = tapes.filter { it.id !in missing }
  present
    .filter { it.lastPlayedAt == null }
    .maxByOrNull { it.addedAt }
    ?.let { return it.id to ShelfSticker.New }
  return present
    .maxByOrNull { it.lastPlayedAt!! }
    ?.takeIf { !it.ejectedRewound }
    ?.let { it.id to ShelfSticker.BeKindRewind }
}
