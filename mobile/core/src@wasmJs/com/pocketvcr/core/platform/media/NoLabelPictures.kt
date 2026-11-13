package com.pocketvcr.core.platform.media

import androidx.compose.ui.graphics.ImageBitmap
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.TapeId
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject

/** Web has no shelf, so no tape has a sleeve to put a picture on. */
@ContributesBinding(AppScope::class)
@Inject
internal class NoLabelPictures : LabelPictures {
  override suspend fun picture(tape: Tape): ImageBitmap? = null

  override suspend fun delete(tape: TapeId) = Unit

  override suspend fun deleteAllExcept(tapes: Set<TapeId>) = Unit
}
