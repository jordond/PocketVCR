package com.pocketvcr.core.platform.export

import co.touchlab.kermit.Logger
import com.pocketvcr.core.platform.media.metadata.Mp4Box
import com.pocketvcr.core.platform.media.metadata.Mp4EpochToUnixEpochSeconds
import com.pocketvcr.core.platform.media.metadata.Mp4FullBoxBytes
import com.pocketvcr.core.platform.media.metadata.Mp4LongDatesVersion
import com.pocketvcr.core.platform.media.metadata.Mp4TypeBytes
import com.pocketvcr.core.platform.media.metadata.mp4Boxes
import com.pocketvcr.core.platform.media.metadata.readExactly
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import okio.Buffer
import okio.FileHandle
import kotlin.time.Instant

private val Dated = setOf("mvhd", "tkhd", "mdhd")
private val Holding = setOf("moov", "trak", "mdia", "udta")

private const val Metadata = "meta"
private val MetadataFirstChildren = setOf("hdlr", "keys", "ilst", "free")

// media3 copies this key from the first video it reads, and Photos reads it before the movie header.
private const val CreationDateKey = "com.apple.quicktime.creationdate"
private const val KeyEntryHeaderBytes = 8L
private const val ValueHeaderBytes = 8L
private const val Utf8Value = 1

private val Log = Logger.withTag("Mp4Dates")

/**
 * Writes [at], in place, over the made and changed times of the movie, track and media headers and over
 * the iPhone creation date. False with no header. A copy of a tape is dated by the tape, not the encoder.
 */
internal fun FileHandle.stampMp4Dates(at: Instant): Boolean {
  val seconds = at.epochSeconds + Mp4EpochToUnixEpochSeconds
  if (seconds < 0) return false
  var stamped = false

  fun walk(
    from: Long,
    end: Long,
  ) {
    mp4Boxes(from, end).forEach { box ->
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

private fun FileHandle.writeDates(
  body: Long,
  end: Long,
  seconds: Long,
): Boolean {
  val version = readExactly(body, Mp4FullBoxBytes)?.readByte()?.toInt() ?: return false
  val dates = Buffer()
  if (version == Mp4LongDatesVersion) {
    dates.writeLong(seconds).writeLong(seconds)
  } else {
    if (seconds > UInt.MAX_VALUE.toLong()) return false
    dates.writeInt(seconds.toInt()).writeInt(seconds.toInt())
  }
  if (body + Mp4FullBoxBytes + dates.size > end) return false
  write(body + Mp4FullBoxBytes, dates, dates.size)
  return true
}

// QuickTime's metadata box has no version and flags and an MP4's has, so it is told by what follows.
private fun FileHandle.writeCreationDate(
  meta: Mp4Box,
  at: Instant,
) {
  val firstType = readExactly(meta.body + Mp4FullBoxBytes, Mp4TypeBytes)?.readUtf8() ?: return
  val children = mp4Boxes(if (firstType in MetadataFirstChildren) meta.body else meta.body + Mp4FullBoxBytes, meta.end)
  val keys = children.firstOrNull { it.type == "keys" } ?: return
  val items = children.firstOrNull { it.type == "ilst" } ?: return
  val index = keyIndex(keys, CreationDateKey) ?: return
  val item = mp4Boxes(items.body, items.end).firstOrNull { it.code == index } ?: return
  val value = mp4Boxes(item.body, item.end).firstOrNull { it.type == "data" } ?: return
  val kind = readExactly(value.body, Mp4FullBoxBytes)?.readInt() ?: return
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

private fun FileHandle.keyIndex(
  keys: Mp4Box,
  key: String,
): Int? {
  val count = readExactly(keys.body + Mp4FullBoxBytes, Mp4TypeBytes)?.readInt() ?: return null
  var offset = keys.body + Mp4FullBoxBytes + Mp4TypeBytes
  for (index in 1..count) {
    if (offset + KeyEntryHeaderBytes > keys.end) return null
    val size = readExactly(offset, Mp4TypeBytes)?.readInt()?.toUInt()?.toLong() ?: return null
    if (size < KeyEntryHeaderBytes || size > keys.end - offset) return null
    val name = readExactly(offset + KeyEntryHeaderBytes, size - KeyEntryHeaderBytes)?.readUtf8() ?: return null
    if (name == key) return index
    offset += size
  }
  return null
}

private val UtcZones = listOf("Z", "+00", "+0000", "+00:00")
private const val ToTheDay = 10
private const val ToTheMinute = 16
private const val ToTheSecond = 19

// Longer than any date a camera writes, so a value this long is left as it is.
private const val LongestDate = 64

/**
 * Null when no ISO-8601 form of [at] in UTC is exactly [length] characters.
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
