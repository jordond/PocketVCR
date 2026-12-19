package com.pocketvcr.feature.library.ui.shelf

import androidx.compose.ui.graphics.ImageBitmap
import com.pocketvcr.core.domain.tape.sleeve.TapeLabels
import com.pocketvcr.core.model.tape.LabelOrigin
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.TapeId
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Reads each picture once, and again only when its source on the tape changes. One that could not be made is
 * tried again then, or once the tape's first video becomes ready.
 */
@AssistedInject
internal class LabelPictureCache(
  @Assisted private val scope: CoroutineScope,
  private val labels: TapeLabels,
) {
  private val mutable = MutableStateFlow<Map<TapeId, ImageBitmap>>(emptyMap())

  /**
   * Leaves a tape out until its picture is ready, and for good when none can be made.
   */
  val pictures: StateFlow<Map<TapeId, ImageBitmap>> = mutable

  private val picturing = mutableMapOf<TapeId, Job>()

  private val pictured = mutableMapOf<TapeId, LabelOrigin?>()

  // Tapes whose picture could not be made while their first video was not ready.
  private val waiting = mutableSetOf<TapeId>()

  fun show(tapes: List<Tape>) {
    tapes
      .filter { it.id !in picturing && (it.id !in pictured || pictured[it.id] != it.labelOrigin || it.nowReady) }
      .forEach { tape ->
        pictured[tape.id] = tape.labelOrigin
        waiting -= tape.id
        picturing[tape.id] =
          scope.launch {
            val picture = labels.picture(tape)
            if (picture != null) {
              mutable.update { it + (tape.id to picture) }
            } else if (!tape.firstReady) {
              waiting += tape.id
            }
            picturing -= tape.id
          }
      }
  }

  private val Tape.firstReady: Boolean get() = parts.first().ready

  private val Tape.nowReady: Boolean get() = id in waiting && firstReady

  suspend fun await(tape: Tape) {
    show(listOf(tape))
    picturing[tape.id]?.join()
  }

  @AssistedFactory
  fun interface Factory {
    fun create(scope: CoroutineScope): LabelPictureCache
  }
}
