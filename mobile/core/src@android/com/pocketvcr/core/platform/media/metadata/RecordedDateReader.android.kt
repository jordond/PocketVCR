package com.pocketvcr.core.platform.media.metadata

import android.media.MediaMetadataRetriever
import androidx.core.net.toUri
import co.touchlab.kermit.Logger
import co.touchlab.kermit.Severity
import com.pocketvcr.core.ktx.nullOnFailure
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.app.AppContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import kotlin.time.Instant

private val Log = Logger.withTag("RecordedDateReader")

internal actual fun platformRecordedDateReader(io: CoroutineDispatcher): RecordedDateReader =
  RecordedDateReader { video ->
    withContext(io) { containerDate(video) }
  }

private fun containerDate(video: VideoRef): Instant? {
  val retriever = MediaMetadataRetriever()
  return try {
    nullOnFailure(Log, "Could not read the container date", Severity.Debug) {
      when (video) {
        is VideoRef.File -> retriever.setDataSource(video.path)
        is VideoRef.Uri -> retriever.setDataSource(AppContext.context, video.uri.toUri())
        is VideoRef.Kept, is VideoRef.Asset -> return null
      }
      parseRecordedDate(retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DATE))
    }
  } finally {
    retriever.release()
  }
}
