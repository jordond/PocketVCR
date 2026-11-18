package com.pocketvcr.core.platform.files

import co.touchlab.kermit.Logger
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import okio.Buffer
import okio.FileHandle
import kotlin.time.Instant

private const val HeaderBytes = 8L
private const val TypeBytes = 4L
private const val LargeSizeBytes = 8L
private const val FullBoxBytes = 4L
private const val ExtendsToTheEnd = 0L
private const val HasLargeSize = 1L
private const val LongDatesVersion = 1

/** Seconds from 1904-01-01T00:00:00Z, where an MP4's clock starts, to 1970-01-01T00:00:00Z. */
private const val Mp4EpochToUnixEpochSeconds = 2_082_844_800L

/** The boxes a movie's dates are kept in, and the boxes on the way to them. */
private val Dated = setOf("mvhd", "tkhd", "mdhd")
private val Holding = setOf("moov", "trak", "mdia", "udta")

/** The box of the movie's own metadata, and the boxes that start it when it is not a full box. */
private const val Metadata = "meta"
private val MetadataFirstChildren = setOf("hdlr", "keys", "ilst", "free")

/**
 * The key an iPhone dates a video by, which media3 copies from the first video it reads into the
 * copy, and which Photos reads before the movie header.
 */
private const val CreationDateKey = "com.apple.quicktime.creationdate"
private const val KeyEntryHeaderBytes = 8L
private const val ValueHeaderBytes = 8L
private const val Utf8Value = 1

private val Log = Logger.withTag("Mp4Dates")

/** A box: its type, and its body from [body] to [end]. */
private class Box(
  val type: String,
  val code: Int,
  val body: Long,
  val end: Long,
)

/**
 * Writes [at] as the time an MP4 was made and last changed, in its movie, track and media headers,
 * which is where a gallery and a player read a video's date from, and as the creation date an
 * iPhone keeps in the movie's metadata. The values are written over the ones there, so nothing else
 * in the file moves. False when there was no header to write them in.
 *
 * An encoder writes the moment it ran or the date of the first video it read, but a copy of a tape
 * is dated by the tape.
 */
internal fun FileHandle.stampMp4Dates(at: Instant): Boolean {
  val seconds = at.epochSeconds + Mp4EpochToUnixEpochSeconds
  if (seconds < 0) return false
  var stamped = false

  fun walk(
    from: Long,
    end: Long,
  ) {
    boxesIn(from, end).forEach { box ->
      when (box.type) {
        in Holding -> walk(box.body, box.end)
        in Dated -> stamped = writeDates(box.body, box.end, seconds) || stamped
        Metadata -> writeCreationDate(box, at)
      }
    }
  }
  walk(0L, size())
  return stamped
}

/** The boxes from [from] to [end], up to the first that does not fit. */
private fun FileHandle.boxesIn(
  from: Long,
  end: Long,
): List<Box> {
  val boxes = mutableListOf<Box>()
  var offset = from
  while (offset + HeaderBytes <= end) {
    val header = read(offset, HeaderBytes) ?: break
    val declared = header.readInt().toUInt().toLong()
    val code = header.peek().readInt()
    val type = header.readUtf8(TypeBytes)
    val size =
      when (declared) {
        ExtendsToTheEnd -> end - offset
        HasLargeSize -> read(offset + HeaderBytes, LargeSizeBytes)?.readLong() ?: break
        else -> declared
      }
    val body = offset + HeaderBytes + if (declared == HasLargeSize) LargeSizeBytes else 0L
    // Compared as what is left, so that a 64-bit size near the largest cannot wrap the sum past the end.
    if (size < body - offset || size > end - offset) break
    boxes += Box(type, code, body, offset + size)
    offset += size
  }
  return boxes
}

/** Writes over the made and changed times of the full box whose body starts at [body]. */
private fun FileHandle.writeDates(
  body: Long,
  end: Long,
  seconds: Long,
): Boolean {
  val version = read(body, FullBoxBytes)?.readByte()?.toInt() ?: return false
  val dates = Buffer()
  if (version == LongDatesVersion) {
    dates.writeLong(seconds).writeLong(seconds)
  } else {
    if (seconds > UInt.MAX_VALUE.toLong()) return false
    dates.writeInt(seconds.toInt()).writeInt(seconds.toInt())
  }
  if (body + FullBoxBytes + dates.size > end) return false
  write(body + FullBoxBytes, dates, dates.size)
  return true
}

/**
 * Writes [at] over the [CreationDateKey] value in [meta], at the length it has, so nothing moves.
 * QuickTime's metadata box has no version and flags and an MP4's has, so it is told by what follows.
 */
private fun FileHandle.writeCreationDate(
  meta: Box,
  at: Instant,
) {
  val firstType = read(meta.body + FullBoxBytes, TypeBytes)?.readUtf8() ?: return
  val children = boxesIn(if (firstType in MetadataFirstChildren) meta.body else meta.body + FullBoxBytes, meta.end)
  val keys = children.firstOrNull { it.type == "keys" } ?: return
  val items = children.firstOrNull { it.type == "ilst" } ?: return
  val index = keyIndex(keys, CreationDateKey) ?: return
  val item = boxesIn(items.body, items.end).firstOrNull { it.code == index } ?: return
  val value = boxesIn(item.body, item.end).firstOrNull { it.type == "data" } ?: return
  val kind = read(value.body, FullBoxBytes)?.readInt() ?: return
  val length = value.end - value.body - ValueHeaderBytes
  if (kind != Utf8Value || length <= 0) return
  if (length > LongestDate) return Log.w { "A creation date of $length characters is left as it is" }
  val date =
    isoDateOfLength(at, length.toInt()) ?: " ".repeat(length.toInt()).also {
      Log.w { "The $length characters of the creation date cannot hold a date, so it is left blank" }
    }
  val bytes = Buffer().writeUtf8(date)
  write(value.body + ValueHeaderBytes, bytes, bytes.size)
}

/** The 1-based index of [key] in the full box [keys], as an item in the list is typed by it. */
private fun FileHandle.keyIndex(
  keys: Box,
  key: String,
): Int? {
  val count = read(keys.body + FullBoxBytes, TypeBytes)?.readInt() ?: return null
  var offset = keys.body + FullBoxBytes + TypeBytes
  for (index in 1..count) {
    if (offset + KeyEntryHeaderBytes > keys.end) return null
    val size = read(offset, TypeBytes)?.readInt()?.toUInt()?.toLong() ?: return null
    if (size < KeyEntryHeaderBytes || size > keys.end - offset) return null
    val name = read(offset + KeyEntryHeaderBytes, size - KeyEntryHeaderBytes)?.readUtf8() ?: return null
    if (name == key) return index
    offset += size
  }
  return null
}

/** The time zones an ISO-8601 date can end with, every one of them UTC. */
private val UtcZones = listOf("Z", "+00", "+0000", "+00:00")
private const val ToTheDay = 10
private const val ToTheMinute = 16
private const val ToTheSecond = 19

/** Longer than any date a camera writes, so a value this long is left as it is rather than filled. */
private const val LongestDate = 64

/**
 * [at] in UTC as an ISO-8601 date and time of exactly [length] characters: the day alone, or to the
 * second, the minute or a fraction of a second ending in one of [UtcZones]. Null when none is that long.
 */
internal fun isoDateOfLength(
  at: Instant,
  length: Int,
): String? {
  val time = at.toLocalDateTime(TimeZone.UTC)

  fun two(value: Int) = value.toString().padStart(2, '0')
  val minute = "${time.date}T${two(time.hour)}:${two(time.minute)}"
  val second = "$minute:${two(time.second)}"
  if (length == ToTheDay) return time.date.toString()
  UtcZones.firstOrNull { ToTheSecond + it.length == length }?.let { return second + it }
  UtcZones.firstOrNull { ToTheMinute + it.length == length }?.let { return minute + it }
  val digits = length - ToTheSecond - 1 - 1
  if (digits < 1) return null
  val fraction =
    time.nanosecond
      .toString()
      .padStart(9, '0')
      .padEnd(digits, '0')
      .take(digits)
  return "$second.${fraction}Z"
}

/** The [count] bytes at [offset], or null when the file ends before them. */
private fun FileHandle.read(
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
