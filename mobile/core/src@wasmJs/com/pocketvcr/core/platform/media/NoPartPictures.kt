package com.pocketvcr.core.platform.media

import androidx.compose.ui.graphics.ImageBitmap
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.core.domain.tape.TapePart
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject

/** Web has no shelf, so no tape has contents to put a picture in. */
@ContributesBinding(AppScope::class)
@Inject
internal class NoPartPictures : PartPictures {
  override suspend fun picture(part: TapePart): ImageBitmap? = null

  override suspend fun delete(part: PartId) = Unit

  override suspend fun deleteAllExcept(parts: Set<PartId>) = Unit
}
