package com.pocketvcr.core.domain.tape.play

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.play.PartLoss
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.media.copies.TapeCopies
import com.pocketvcr.core.platform.video.VideoAccess
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject

@ContributesBinding(AppScope::class)
@Inject
internal class DefaultTapeAvailability(
  private val access: VideoAccess,
  private val copies: TapeCopies,
) : TapeAvailability {
  override suspend fun lost(tape: Tape): PartLoss = lost(listOf(tape))[tape.id] ?: PartLoss.None

  override suspend fun lost(tapes: List<Tape>): Map<TapeId, PartLoss> {
    val missing = access.missing(tapes.flatMap { tape -> tape.parts.map { it.video } }.distinct())
    if (missing.isEmpty()) return emptyMap()
    // Reads each copy's file name only, so a video on several tapes is looked up once.
    val held = missing.filterTo(mutableSetOf<VideoRef>()) { copies.holds(it) }
    val limited = access.libraryLimited()
    return tapes
      .associate { tape ->
        val (copied, gone) = tape.parts.filter { it.video in missing }.partition { it.video in held }
        tape.id to
          PartLoss(
            gone = gone.mapTo(mutableSetOf()) { it.id },
            // Takes in a video held as a copy too: a deleted video and one left out of the selection look the same.
            outside =
              if (limited) {
                (gone + copied).filter { access.mayBeOutsideSelection(it.video) }.mapTo(mutableSetOf()) { it.id }
              } else {
                emptySet()
              },
            copyOnly = copied.mapTo(mutableSetOf()) { it.id },
          )
      }.filterValues { !it.none || it.copyOnly.isNotEmpty() }
  }
}
