package com.pocketvcr.feature.library.ui.shelf

import androidx.compose.runtime.Immutable
import co.touchlab.kermit.Logger
import com.pocketvcr.core.domain.library.LibraryWatch
import com.pocketvcr.core.domain.tape.play.TapeAvailability
import com.pocketvcr.core.ktx.launchReporting
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.play.PartLoss
import com.pocketvcr.core.model.tape.video.VideoRef
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow

private val Log = Logger.withTag("ShelfLosses")

@AssistedInject
internal class ShelfLosses(
  @Assisted private val scope: CoroutineScope,
  @Assisted private val tapes: () -> List<Tape>,
  private val availability: TapeAvailability,
  private val library: LibraryWatch,
) {
  private var checkedVideos: Set<VideoRef>? = null
  private var checking: Job? = null
  private var watching: Job? = null

  private val mutable = MutableSharedFlow<Found>(replay = 1)

  /**
   * Gives every answer, also one equal to the last, since the tapes it was asked for may differ.
   */
  val found: Flow<Found> = mutable

  fun check(videos: Set<VideoRef>) = ask(videos, force = false)

  fun recheck() =
    ask(
      tapes()
        .flatMap { tape -> tape.parts.map { it.video } }
        .toSet(),
      force = true,
    )

  /**
   * Call again once access is answered: a library that has not been asked about reports no changes.
   */
  fun watch() {
    watching?.cancel()
    watching =
      scope.launchReporting(Log, "Could not follow the library's changes") { library.changes().collect { recheck() } }
  }

  private fun ask(
    videos: Set<VideoRef>,
    force: Boolean,
  ) {
    if (!force && videos == checkedVideos) return
    checkedVideos = videos
    checking?.cancel()
    checking =
      scope.launchReporting(Log, "Could not read which videos on the shelf are gone") {
        val losses = availability.lost(tapes())
        val found =
          Found(
            gone = losses.partsOf(PartLoss::gone),
            outside = losses.partsOf(PartLoss::outside),
            copyOnly = losses.partsOf(PartLoss::copyOnly),
          )
        mutable.emit(found)
      }
  }

  /**
   * Has no entry for a tape with no video gone, and in [copyOnly] none for a tape with no video held only as a copy.
   */
  @Immutable
  internal data class Found(
    val gone: Map<TapeId, Set<PartId>>,
    val outside: Map<TapeId, Set<PartId>>,
    val copyOnly: Map<TapeId, Set<PartId>> = emptyMap(),
  )

  @AssistedFactory
  fun interface Factory {
    fun create(
      scope: CoroutineScope,
      tapes: () -> List<Tape>,
    ): ShelfLosses
  }
}

// Leaves out a tape with none.
private fun Map<TapeId, PartLoss>.partsOf(which: (PartLoss) -> Set<PartId>): Map<TapeId, Set<PartId>> =
  mapValues { which(it.value) }.filterValues { it.isNotEmpty() }
