package com.pocketvcr.core.platform.media.pictures

import androidx.compose.ui.graphics.ImageBitmap
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.di.IoDispatcher
import com.pocketvcr.core.model.library.DeviceVideoId
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineDispatcher

internal interface DeviceThumbnails {
  /**
   * At least [sizePx] on its short side, filling a square, or null when none can be made.
   */
  suspend fun thumbnail(
    id: DeviceVideoId,
    sizePx: Int,
  ): ImageBitmap?
}

internal object NoDeviceThumbnails : DeviceThumbnails {
  override suspend fun thumbnail(
    id: DeviceVideoId,
    sizePx: Int,
  ): ImageBitmap? = null
}

internal expect fun platformDeviceThumbnails(io: CoroutineDispatcher): DeviceThumbnails

@BindingContainer
@ContributesTo(AppScope::class)
internal object DeviceThumbnailsBindings {
  @Provides
  @SingleIn(AppScope::class)
  fun provideDeviceThumbnails(
    @IoDispatcher io: CoroutineDispatcher,
  ): DeviceThumbnails = platformDeviceThumbnails(io)
}
