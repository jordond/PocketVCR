package com.pocketvcr.core.data.library

import androidx.compose.ui.graphics.ImageBitmap
import co.touchlab.kermit.Logger
import com.pocketvcr.core.ktx.nullOnFailure
import com.pocketvcr.core.model.library.DeviceVideoId
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.media.pictures.DeviceThumbnails
import com.pocketvcr.core.platform.video.VideoDownloads
import dev.zacsweers.metro.Inject

private val Log = Logger.withTag("LibraryVideos")

@Inject
internal class LibraryVideos(
  private val thumbnails: DeviceThumbnails,
  private val downloads: VideoDownloads,
) {
  suspend fun thumbnail(
    id: DeviceVideoId,
    sizePx: Int,
  ): ImageBitmap? = thumbnails.thumbnail(id, sizePx)

  /**
   * Tells whether [video] is only in iCloud. A failure to find out counts as on the device, so false
   * also means "could not tell".
   */
  suspend fun inCloud(video: VideoRef): Boolean =
    nullOnFailure(Log, "Could not read whether a video is only in iCloud") { downloads.pending(video) != null } ?: false
}
