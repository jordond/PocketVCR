package com.pocketvcr.core.platform.video

import android.provider.MediaStore
import androidx.core.net.toUri
import co.touchlab.kermit.Logger
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.app.AppContext
import com.pocketvcr.core.platform.storage.fileStamp
import io.github.vinceglb.filekit.PlatformFile
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.FileNotFoundException

private val Log = Logger.withTag("VideoSourceStamp")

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

// [Unstamped] for a row with no size or modified time, or rejected columns. Null for a missing row or unreadable video.
private fun contentStamp(uri: String): String? =
  try {
    val columns = arrayOf(MediaStore.MediaColumns.SIZE, MediaStore.MediaColumns.DATE_MODIFIED)
    AppContext.context.contentResolver.query(uri.toUri(), columns, null, null, null)?.use {
      if (!it.moveToFirst()) {
        null
      } else if (it.isNull(0) || it.isNull(1)) {
        Unstamped
      } else {
        "${it.getLong(0)}-${it.getLong(1)}"
      }
    }
  } catch (denied: SecurityException) {
    Log.d(denied) { "A video may not be read for its stamp" }
    null
  } catch (gone: FileNotFoundException) {
    Log.d(gone) { "A video to stamp is gone" }
    null
  } catch (failure: Exception) {
    Log.w(failure) { "The provider refused a video's stamp columns" }
    Unstamped
  }
