package com.pocketvcr.core.platform.media.pictures

import androidx.compose.ui.graphics.ImageBitmap
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.TapePart
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject

/**
 * Web has no shelf.
 */
@ContributesBinding(AppScope::class)
@Inject
internal class NoLabelPictures : LabelPictures {
  override suspend fun stored(tape: TapeId): ImageBitmap? = null

  override suspend fun make(
    tape: TapeId,
    part: TapePart,
  ): ImageBitmap? = null

  override suspend fun delete(tape: TapeId) = Unit

  override suspend fun setAside(tape: TapeId) = Unit

  override suspend fun putBack(tape: TapeId) = Unit

  override suspend fun dropAside(tape: TapeId) = Unit

  override suspend fun deleteAllExcept(tapes: Set<TapeId>) = Unit
}
