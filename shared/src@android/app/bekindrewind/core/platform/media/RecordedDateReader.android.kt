package app.bekindrewind.core.platform.media

import android.media.MediaMetadataRetriever
import androidx.core.net.toUri
import app.bekindrewind.core.domain.tape.VideoRef
import io.github.vinceglb.filekit.FileKit
import io.github.vinceglb.filekit.context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import kotlin.time.Instant

internal actual fun platformRecordedDateReader(): RecordedDateReader =
  RecordedDateReader { video ->
    withContext(Dispatchers.IO) { containerDate(video) }
  }

private fun containerDate(video: VideoRef): Instant? {
  val retriever = MediaMetadataRetriever()
  return try {
    when (video) {
      is VideoRef.File -> retriever.setDataSource(video.path)
      is VideoRef.Uri -> retriever.setDataSource(FileKit.context, video.uri.toUri())
      is VideoRef.Kept, is VideoRef.Asset -> return null
    }
    parseRecordedDate(retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DATE))
  } catch (_: Exception) {
    null
  } finally {
    retriever.release()
  }
}
