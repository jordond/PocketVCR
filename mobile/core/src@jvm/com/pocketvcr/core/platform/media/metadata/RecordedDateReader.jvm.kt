package com.pocketvcr.core.platform.media.metadata

import co.touchlab.kermit.Logger
import co.touchlab.kermit.Severity
import com.pocketvcr.core.ktx.nullOnFailure
import com.pocketvcr.core.model.tape.video.VideoRef
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import okio.FileSystem
import okio.Path.Companion.toOkioPath
import java.io.File
import kotlin.time.Instant

private const val LongDateBytes = 8L
private val Log = Logger.withTag("RecordedDateReader")

internal actual fun platformRecordedDateReader(io: CoroutineDispatcher): RecordedDateReader =
  RecordedDateReader { video ->
    if (video is VideoRef.File) {
      withContext(io) {
        nullOnFailure(Log, "Could not read the movie header", Severity.Debug) { movieCreationTime(File(video.path)) }
      }
    } else {
      null
    }
  }

/**
 * Reads the `mvhd` box of an MP4 or QuickTime file.
 */
internal fun movieCreationTime(file: File): Instant? =
  FileSystem.SYSTEM.openReadOnly(file.toOkioPath()).use { handle ->
    val movie = handle.mp4Boxes(0, handle.size()).firstOrNull { it.type == "moov" } ?: return null
    val header = handle.mp4Boxes(movie.body, movie.end).firstOrNull { it.type == "mvhd" } ?: return null
    val version = handle.readExactly(header.body, Mp4FullBoxBytes)?.readByte()?.toInt() ?: return null
    val at = header.body + Mp4FullBoxBytes
    val seconds =
      if (version == Mp4LongDatesVersion) {
        handle.readExactly(at, LongDateBytes)?.readLong()
      } else {
        handle
          .readExactly(at, Mp4TypeBytes)
          ?.readInt()
          ?.toUInt()
          ?.toLong()
      } ?: return null
    Instant.fromEpochSeconds(seconds - Mp4EpochToUnixEpochSeconds).takeUnless { it < QuickTimeEpochEnd }
  }
