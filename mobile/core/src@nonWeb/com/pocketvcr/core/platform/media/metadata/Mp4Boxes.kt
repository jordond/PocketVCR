package com.pocketvcr.core.platform.media.metadata

import okio.Buffer
import okio.FileHandle

// An MP4's clock starts at 1904-01-01T00:00:00Z.
internal const val Mp4EpochToUnixEpochSeconds = 2_082_844_800L

// Also the length of any other four-byte field read with it: a count, or an entry's size.
internal const val Mp4TypeBytes = 4L

internal const val Mp4FullBoxBytes = 4L

// Any other version has 32-bit times.
internal const val Mp4LongDatesVersion = 1

private const val HeaderBytes = 8L
private const val LargeSizeBytes = 8L
private const val ExtendsToTheEnd = 0L
private const val HasLargeSize = 1L

internal class Mp4Box(
  val type: String,
  val code: Int,
  val body: Long,
  val end: Long,
)

/**
 * Stops at the first that does not fit.
 */
internal fun FileHandle.mp4Boxes(
  from: Long,
  end: Long,
): List<Mp4Box> {
  val boxes = mutableListOf<Mp4Box>()
  var offset = from
  while (offset + HeaderBytes <= end) {
    val header = readExactly(offset, HeaderBytes) ?: break
    val declared = header.readInt().toUInt().toLong()
    val code = header.peek().readInt()
    val type = header.readUtf8(Mp4TypeBytes)
    val size =
      when (declared) {
        ExtendsToTheEnd -> end - offset
        HasLargeSize -> readExactly(offset + HeaderBytes, LargeSizeBytes)?.readLong() ?: break
        else -> declared
      }
    val body = offset + HeaderBytes + if (declared == HasLargeSize) LargeSizeBytes else 0L
    // Compared as what is left, so that a 64-bit size near the largest cannot wrap the sum past the end.
    if (size < body - offset || size > end - offset) break
    boxes += Mp4Box(type, code, body, offset + size)
    offset += size
  }
  return boxes
}

/**
 * Null when the file ends before them.
 */
internal fun FileHandle.readExactly(
  offset: Long,
  count: Long,
): Buffer? {
  val bytes = Buffer()
  var read = 0L
  while (read < count) {
    val got = read(offset + read, bytes, count - read)
    if (got <= 0) return null
    read += got
  }
  return bytes
}
