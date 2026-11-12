package app.bekindrewind.core.platform.files

import android.content.ContentResolver
import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.core.net.toUri
import app.bekindrewind.core.domain.library.LibraryAccess
import app.bekindrewind.core.domain.tape.VideoRef
import io.github.vinceglb.filekit.FileKit
import io.github.vinceglb.filekit.context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import java.io.File

internal actual fun platformVideoAccess(): VideoAccess = ContentVideos

private object ContentVideos : VideoAccess {
  private val grants by lazy { VideoLibraryGrants(FileKit.context) }

  override fun keep(video: VideoRef) {
    val uri = (video as? VideoRef.Uri)?.uri?.toUri()
    if (uri != null && uri.scheme == ContentResolver.SCHEME_CONTENT && !isMediaStoreVideo(uri.toString())) {
      try {
        FileKit.context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
      } catch (_: SecurityException) {
        // Not every provider gives a grant that can be kept. Such a tape plays now and is missing later.
      }
    }
  }

  override fun libraryLimited(): Boolean = grants.access() == LibraryAccess.Limited

  override fun mayBeOutsideSelection(video: VideoRef): Boolean = video is VideoRef.Uri && isMediaStoreVideo(video.uri)

  override suspend fun missing(videos: List<VideoRef>): Set<VideoRef> =
    withContext(Dispatchers.IO) {
      val resolver = FileKit.context.contentResolver
      val granted =
        resolver.persistedUriPermissions
          .filter { it.isReadPermission }
          .map { it.uri.toString() }
          .toSet()
      videos.filterTo(mutableSetOf()) { video ->
        when (video) {
          is VideoRef.File -> {
            !File(video.path).exists()
          }
          is VideoRef.Uri -> {
            val uri = video.uri.toUri()
            uri.scheme == ContentResolver.SCHEME_CONTENT &&
              isMissingContent(
                uri = video.uri,
                stamp = video.stamp,
                granted = granted,
                hasRow = { resolver.hasRow(it.toUri()) },
                stampOf = { resolver.stampOf(it.toUri()) },
              )
          }
          is VideoRef.Kept, is VideoRef.Asset -> {
            false
          }
        }
      }
    }

  private fun ContentResolver.stampOf(uri: Uri): String? =
    try {
      query(uri, arrayOf(MediaStore.Video.Media.DATE_ADDED, MediaStore.Video.Media.SIZE), null, null, null)?.use {
        if (it.moveToFirst()) videoStamp(dateAddedSeconds = it.getLong(0), sizeBytes = it.getLong(1)) else null
      }
    } catch (_: Exception) {
      null
    }

  private fun ContentResolver.hasRow(uri: Uri): Boolean =
    try {
      query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { it.moveToFirst() } ?: false
    } catch (_: Exception) {
      false
    }
}
