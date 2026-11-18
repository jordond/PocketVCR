package com.pocketvcr.core.platform.files

import android.provider.MediaStore
import androidx.core.net.toUri
import com.pocketvcr.core.domain.tape.VideoRef
import io.github.vinceglb.filekit.FileKit
import io.github.vinceglb.filekit.PlatformFile
import io.github.vinceglb.filekit.context
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.FileNotFoundException

internal actual fun platformVideoSourceStamp(io: CoroutineDispatcher): VideoSourceStamp =
  VideoSourceStamp { video ->
    withContext(io) {
      when (video) {
        is VideoRef.File -> fileStamp(PlatformFile(video.path))
        is VideoRef.Uri -> contentStamp(video.uri)
        is VideoRef.Kept, is VideoRef.Asset -> Unstamped
      }
    }
  }

/**
 * A row with no size or modified time, or a provider that rejects the columns, is [Unstamped] every
 * time. A row that is not there, or a video the app may not read, is null: it cannot be reached.
 */
private fun contentStamp(uri: String): String? =
  try {
    val columns = arrayOf(MediaStore.MediaColumns.SIZE, MediaStore.MediaColumns.DATE_MODIFIED)
    FileKit.context.contentResolver.query(uri.toUri(), columns, null, null, null)?.use {
      if (!it.moveToFirst()) {
        null
      } else if (it.isNull(0) || it.isNull(1)) {
        Unstamped
      } else {
        "${it.getLong(0)}-${it.getLong(1)}"
      }
    }
  } catch (_: SecurityException) {
    null
  } catch (_: FileNotFoundException) {
    null
  } catch (_: Exception) {
    Unstamped
  }
