package app.bekindrewind.core.platform.media

import app.bekindrewind.core.domain.tape.VideoRef
import app.bekindrewind.core.platform.files.keptVideosDirectory
import app.bekindrewind.core.platform.files.photoLibraryAsset
import io.github.vinceglb.filekit.PlatformFile
import io.github.vinceglb.filekit.path
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import platform.AVFoundation.AVMetadataCommonKeyCreationDate
import platform.AVFoundation.AVMetadataItem
import platform.AVFoundation.AVURLAsset
import platform.AVFoundation.commonKey
import platform.AVFoundation.commonMetadata
import platform.AVFoundation.dateValue
import platform.Foundation.NSDate
import platform.Foundation.NSURL
import platform.Foundation.timeIntervalSince1970
import kotlin.time.Instant

private const val MillisecondsPerSecond = 1000

internal actual fun platformRecordedDateReader(): RecordedDateReader =
  RecordedDateReader { video ->
    withContext(Dispatchers.Default) {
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

private fun NSDate.toInstant(): Instant =
  Instant.fromEpochMilliseconds((timeIntervalSince1970 * MillisecondsPerSecond).toLong())
