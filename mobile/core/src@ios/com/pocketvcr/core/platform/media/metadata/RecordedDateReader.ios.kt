package com.pocketvcr.core.platform.media.metadata

import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.library.photoLibraryAsset
import com.pocketvcr.core.platform.library.toInstant
import com.pocketvcr.core.platform.storage.keptVideosDirectory
import io.github.vinceglb.filekit.PlatformFile
import io.github.vinceglb.filekit.path
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import platform.AVFoundation.AVMetadataCommonKeyCreationDate
import platform.AVFoundation.AVMetadataItem
import platform.AVFoundation.AVURLAsset
import platform.AVFoundation.commonKey
import platform.AVFoundation.commonMetadata
import platform.AVFoundation.dateValue
import platform.Foundation.NSURL
import kotlin.time.Instant

internal actual fun platformRecordedDateReader(io: CoroutineDispatcher): RecordedDateReader =
  RecordedDateReader { video ->
    withContext(io) {
      when (video) {
        is VideoRef.Asset -> photoLibraryAsset(video.id)?.creationDate?.toInstant()
        is VideoRef.Kept -> assetDate(NSURL.fileURLWithPath(PlatformFile(keptVideosDirectory(), video.name).path))
        is VideoRef.File -> assetDate(NSURL.fileURLWithPath(video.path))
        is VideoRef.Uri -> NSURL.URLWithString(video.uri)?.let(::assetDate)
      }
    }
  }

private fun assetDate(url: NSURL): Instant? =
  AVURLAsset
    .URLAssetWithURL(url, null)
    .commonMetadata
    .filterIsInstance<AVMetadataItem>()
    .firstOrNull { it.commonKey == AVMetadataCommonKeyCreationDate }
    ?.dateValue
    ?.toInstant()
