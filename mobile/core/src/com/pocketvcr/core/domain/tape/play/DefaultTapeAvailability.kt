package com.pocketvcr.core.domain.tape.play

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.play.PartLoss
import com.pocketvcr.core.platform.video.VideoAccess
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject

@ContributesBinding(AppScope::class)
@Inject
internal class DefaultTapeAvailability(
  private val access: VideoAccess,
) : TapeAvailability {
  override suspend fun lost(tape: Tape): PartLoss = lost(listOf(tape))[tape.id] ?: PartLoss.None

  override suspend fun lost(tapes: List<Tape>): Map<TapeId, PartLoss> {
    val missing = access.missing(tapes.flatMap { tape -> tape.parts.map { it.video } }.distinct())
    if (missing.isEmpty()) return emptyMap()
    val limited = access.libraryLimited()
    return tapes
      .associate { tape ->
        val gone = tape.parts.filter { it.video in missing }
        tape.id to
          PartLoss(
            gone = gone.mapTo(mutableSetOf()) { it.id },
            outside =
              if (limited) {
                gone
                  .filter {
                    access.mayBeOutsideSelection(
                      it.video,
                    )
                  }.mapTo(mutableSetOf()) { it.id }
              } else {
                emptySet()
              },
          )
      }.filterValues { !it.none }
  }
}
