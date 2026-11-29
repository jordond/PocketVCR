package com.pocketvcr.core.platform.media.pictures

import androidx.compose.ui.graphics.ImageBitmap
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.TapePart
import kotlinx.coroutines.CompletableDeferred

/**
 * [make] puts [picture] [onDisk] only once finished, as a real one is put in place whole. [hold] stops it part way.
 */
internal class FakeLabelPictures(
  var picture: ImageBitmap? = null,
) : LabelPictures {
  val made = mutableListOf<TapeId>()
  val deleted = mutableListOf<TapeId>()
  var spared: Set<TapeId>? = null
  var onDisk: ImageBitmap? = null
  var hold: CompletableDeferred<Unit>? = null

  override suspend fun stored(tape: TapeId): ImageBitmap? = onDisk

  override suspend fun make(
    tape: TapeId,
    part: TapePart,
  ): ImageBitmap? {
    made += tape
    hold?.await()
    val taken = picture ?: return null
    onDisk = taken
    return taken
  }

  override suspend fun delete(tape: TapeId) {
    deleted += tape
  }

  override suspend fun deleteAllExcept(tapes: Set<TapeId>) {
    spared = tapes
  }
}
