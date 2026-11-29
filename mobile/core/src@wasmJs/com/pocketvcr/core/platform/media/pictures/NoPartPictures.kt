package com.pocketvcr.core.platform.media.pictures

import androidx.compose.ui.graphics.ImageBitmap
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.TapePart
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject

/**
 * Web has no shelf.
 */
@ContributesBinding(AppScope::class)
@Inject
internal class NoPartPictures : PartPictures {
  override suspend fun picture(part: TapePart): ImageBitmap? = null

  override suspend fun delete(part: PartId) = Unit

  override suspend fun deleteAllExcept(parts: Set<PartId>) = Unit
}
