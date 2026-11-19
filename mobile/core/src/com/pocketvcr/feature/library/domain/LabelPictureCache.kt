package com.pocketvcr.feature.library.domain

import androidx.compose.ui.graphics.ImageBitmap
import com.pocketvcr.core.domain.tape.LabelSource
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.TapeLabels
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * The label pictures of the tapes a screen shows, each read once in [scope]. A picture is read
 * again when its source on the tape changes, and one that could not be made is not tried again
 * until then.
 */
internal class LabelPictureCache(
  private val labels: TapeLabels,
  private val scope: CoroutineScope,
) {
  private val mutable = MutableStateFlow<Map<TapeId, ImageBitmap>>(emptyMap())

  /** A tape is absent until its picture is ready, and stays absent when none can be made. */
  val pictures: StateFlow<Map<TapeId, ImageBitmap>> = mutable

  private val picturing = mutableMapOf<TapeId, Job>()

  /** What each tape's picture was last read for. */
  private val pictured = mutableMapOf<TapeId, LabelSource?>()

  /** Reads the picture of each of [tapes] that has none for its source yet. */
  fun show(tapes: List<Tape>) {
    tapes
      .filter { it.id !in picturing && (it.id !in pictured || pictured[it.id] != it.labelSource) }
      .forEach { tape ->
        pictured[tape.id] = tape.labelSource
        picturing[tape.id] =
          scope.launch {
            val picture = labels.picture(tape)
            if (picture != null) mutable.update { it + (tape.id to picture) }
            picturing -= tape.id
          }
      }
  }

  /** Returns once the picture of [tape] is read, or cannot be. */
  suspend fun await(tape: Tape) {
    show(listOf(tape))
    picturing[tape.id]?.join()
  }
}
