package com.pocketvcr.feature.player.ui

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.TapePart
import com.pocketvcr.core.model.tape.play.PlaybackOutcome
import com.pocketvcr.core.model.tape.play.ProbesAtOnce
import com.pocketvcr.core.model.tape.prepare.PreparingPart
import com.pocketvcr.core.platform.media.pictures.PartPictures
import com.pocketvcr.ui.contents.ContentsEntry
import com.pocketvcr.ui.contents.RowKind
import com.pocketvcr.ui.contents.contentsRows
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

/**
 * Fixes the videos the deck plays when the tape goes in, because the deck is never loaded again. A video that becomes
 * ready after is shown as ready for next time, not as one still being made.
 */
internal class PlayerContents(
  private val scope: CoroutineScope,
  private val pictures: PartPictures,
) {
  @Immutable
  data class State(
    val listed: Boolean = false,
    val rows: List<ContentsEntry> = emptyList(),
    val pictures: Map<PartId, ImageBitmap> = emptyMap(),
  )

  private val mutable = MutableStateFlow(State())
  val state: StateFlow<State> = mutable

  var handed = emptyList<TapePart>()
    private set

  private var tape: Tape? = null
  private var handedIds = emptySet<PartId>()
  private var sourced: PlaybackOutcome.Ready? = null
  private var preparing = emptyList<PreparingPart>()
  private val drawing = mutableSetOf<PartId>()
  private val permits = Semaphore(ProbesAtOnce)

  fun loaded(
    inserting: Tape,
    sourced: PlaybackOutcome.Ready,
  ) {
    // A tape delivered while the videos were being sourced is newer than the one the load began with.
    if (tape == null) tape = inserting
    handed = sourced.parts.map { it.part }
    handedIds = handed.mapTo(mutableSetOf()) { it.id }
    this.sourced = sourced
    refresh()
    draw()
  }

  fun follow(current: Tape) {
    tape = current
    refresh()
  }

  fun follow(queued: List<PreparingPart>) {
    preparing = queued
    refresh()
  }

  fun row(part: PartId): ContentsEntry? = mutable.value.rows.firstOrNull { it.id == part }

  fun open(open: Boolean) {
    mutable.update { it.copy(listed = open) }
    if (open) draw()
  }

  private fun refresh() {
    val shown = tape ?: return
    val known = sourced ?: return
    val later =
      shown.parts
        .filter { it.ready && it.id !in handedIds && it.id !in known.gone && it.id !in known.unplayed }
        .mapTo(mutableSetOf()) { it.id }
    val parked = known.unplayed.associateWith { RowKind.Skipped } + later.associateWith { RowKind.Later }
    val rows =
      contentsRows(shown, known.gone + known.unplayed + later, known.outside, known.probed, preparing, parked)
    mutable.update { it.copy(rows = rows) }
    if (mutable.value.listed) draw()
  }

  // Draws a few pictures at a time, each once. One that could not be made is tried again the next time the list opens.
  private fun draw() {
    val shown = tape ?: return
    val gone = sourced?.gone.orEmpty()
    shown.parts
      .filter { it.id !in gone && it.id !in mutable.value.pictures && drawing.add(it.id) }
      .forEach { part ->
        scope.launch {
          try {
            permits.withPermit { pictures.picture(part) }?.let { picture ->
              mutable.update { it.copy(pictures = it.pictures + (part.id to picture)) }
            }
          } finally {
            drawing -= part.id
          }
        }
      }
  }
}
