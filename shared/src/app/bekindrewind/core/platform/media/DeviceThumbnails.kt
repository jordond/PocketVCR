package app.bekindrewind.core.platform.media

import androidx.compose.ui.graphics.ImageBitmap
import app.bekindrewind.core.di.AppScope
import app.bekindrewind.core.domain.library.DeviceVideoId
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn

interface DeviceThumbnails {
  /** A frame of the video, at least [sizePx] on its short side, filling a square, or null when none can be made. */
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

internal expect fun platformDeviceThumbnails(): DeviceThumbnails

@BindingContainer
@ContributesTo(AppScope::class)
internal object DeviceThumbnailsModule {
  @Provides
  @SingleIn(AppScope::class)
  fun provideDeviceThumbnails(): DeviceThumbnails = platformDeviceThumbnails()
}
