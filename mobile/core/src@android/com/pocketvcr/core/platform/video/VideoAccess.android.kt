package com.pocketvcr.core.platform.video

import android.content.ContentResolver
import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.core.net.toUri
import co.touchlab.kermit.Logger
import co.touchlab.kermit.Severity
import com.pocketvcr.core.ktx.nullOnFailure
import com.pocketvcr.core.model.library.LibraryAccess
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.app.AppContext
import com.pocketvcr.core.platform.library.AppVideoLibraryGrants
import com.pocketvcr.core.platform.library.VideoLibraryGrants
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.File

private val Log = Logger.withTag("VideoAccess")

internal actual fun platformVideoAccess(io: CoroutineDispatcher): VideoAccess = ContentVideos(io, AppVideoLibraryGrants)

private class ContentVideos(
  private val io: CoroutineDispatcher,
  private val grants: VideoLibraryGrants,
) : VideoAccess {
  override fun keep(video: VideoRef) {
    val uri = (video as? VideoRef.Uri)?.uri?.toUri()
    if (uri != null && uri.scheme == ContentResolver.SCHEME_CONTENT && !isMediaStoreVideo(uri.toString())) {
      try {
        AppContext.context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
      } catch (refused: SecurityException) {
        // Not every provider gives a grant that can be kept. Such a tape plays now and is missing later.
        Log.d(refused) { "No lasting grant for a picked video" }
      }
    }
  }

  override fun libraryLimited(): Boolean = grants.access() == LibraryAccess.Limited

  override fun mayBeOutsideSelection(video: VideoRef): Boolean = video is VideoRef.Uri && isMediaStoreVideo(video.uri)

  override suspend fun missing(videos: List<VideoRef>): Set<VideoRef> =
    withContext(io) {
      val resolver = AppContext.context.contentResolver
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
    nullOnFailure(Log, "Could not read the stamp of a video", Severity.Debug) {
      query(uri, arrayOf(MediaStore.Video.Media.DATE_ADDED, MediaStore.Video.Media.SIZE), null, null, null)?.use {
        if (it.moveToFirst()) videoStamp(dateAddedSeconds = it.getLong(0), sizeBytes = it.getLong(1)) else null
      }
    }

  private fun ContentResolver.hasRow(uri: Uri): Boolean =
    nullOnFailure(Log, "Could not look a video up", Severity.Debug) {
      query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { it.moveToFirst() }
    } ?: false
}
