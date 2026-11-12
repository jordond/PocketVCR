package app.bekindrewind.core.platform.media

import app.bekindrewind.core.domain.tape.VideoRef
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import java.io.File
import java.io.RandomAccessFile
import kotlin.time.Instant

private const val SecondsFromQuickTimeToUnixEpoch = 2_082_844_800L
private const val BoxHeaderSize = 8L
private const val LargeBoxHeaderSize = 16L
private const val UnsignedIntMask = 0xFFFFFFFFL

internal actual fun platformRecordedDateReader(): RecordedDateReader =
  RecordedDateReader { video ->
    if (video is VideoRef.File) {
      withContext(Dispatchers.IO) {
        try {
          movieCreationTime(File(video.path))
        } catch (_: Exception) {
          null
        }
      }
    } else {
      null
    }
  }

/** The creation time in the `mvhd` box of an MP4 or QuickTime file, or null when there is none. */
internal fun movieCreationTime(file: File): Instant? =
  RandomAccessFile(file, "r").use { input ->
    val movie = findBox(input, "moov", 0, input.length()) ?: return null
    val header = findBox(input, "mvhd", movie.first, movie.second) ?: return null
    input.seek(header.first)
    val version = input.readUnsignedByte()
    input.skipBytes(3)
    val seconds = if (version == 1) input.readLong() else input.readInt().toLong() and UnsignedIntMask
    Instant.fromEpochSeconds(seconds - SecondsFromQuickTimeToUnixEpoch).takeUnless { it < QuickTimeEpochEnd }
  }

/** The start and end of the content of the first box called [type] between [from] and [until]. */
private fun findBox(
  input: RandomAccessFile,
  type: String,
  from: Long,
  until: Long,
): Pair<Long, Long>? {
  var at = from
  while (at + BoxHeaderSize <= until) {
    input.seek(at)
    val size = input.readInt().toLong() and UnsignedIntMask
    val name = ByteArray(4).also(input::readFully).decodeToString()
    val headerSize = if (size == 1L) LargeBoxHeaderSize else BoxHeaderSize
    val end =
      when (size) {
        0L -> until
        1L -> at + input.readLong()
        else -> at + size
      }
    if (end < at + headerSize || end > until) return null
    if (name == type) return (at + headerSize) to end
    at = end
  }
  return null
}
