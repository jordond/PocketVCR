package com.pocketvcr.core.platform.analytics

import co.touchlab.kermit.Logger
import okio.FileSystem
import okio.IOException
import okio.Path
import okio.buffer
import okio.use

private val Log = Logger.withTag("Analytics")

/** One file of the queue: a batch as it will be sent, written once and never rewritten. */
internal data class SegmentRef(
  /** The file's name: `<written at, epoch ms>-<sequence>-<events>.jsonl`, so names sort by age. */
  val name: String,
  val writtenAt: Long,
  val events: Int,
  val bytes: Long,
)

internal data class Segment(
  val head: BatchHead,
  val events: List<QueuedEvent>,
)

/**
 * The queue on disk (docs/decisions.md, D289): each write is a file of its own, JSON lines, the
 * batch's head first and then at most 50 events. An accepted batch is one file deleted, and nothing
 * is ever rewritten. Every failure here loses events and is otherwise ignored.
 */
internal interface Segments {
  /** Every segment, oldest first. */
  fun list(): List<SegmentRef>

  /** Writes [events] under [head] as a new segment, or null when it could not be written. */
  fun write(
    head: BatchHead,
    events: List<QueuedEvent>,
    at: Long,
  ): SegmentRef?

  /** The segment's batch, or null when its head cannot be read. A line that cannot be read is skipped. */
  fun read(ref: SegmentRef): Segment?

  fun delete(ref: SegmentRef)

  /** Deletes every segment. */
  fun clear()
}

/** The queue's directory, under the platform's cache directory. */
internal const val UsageQueueDirectory = "usage_counts"

private const val Extension = ".jsonl"
private val NameShape = Regex("^(\\d{1,15})-(\\d{1,6})-(\\d{1,3})\\$Extension$")

/** [Segments] as files of [directory], which is made on the first write. */
internal class FileSegments(
  private val files: FileSystem,
  private val directory: Path,
) : Segments {
  private var sequence = 0

  override fun list(): List<SegmentRef> =
    try {
      files
        .listOrNull(directory)
        .orEmpty()
        .mapNotNull { path -> refOf(path.name, files.metadataOrNull(path)?.size ?: 0) }
        .sortedWith(compareBy({ it.writtenAt }, { it.name }))
    } catch (failure: IOException) {
      Log.d(failure) { "Could not list the queue" }
      emptyList()
    }

  override fun write(
    head: BatchHead,
    events: List<QueuedEvent>,
    at: Long,
  ): SegmentRef? {
    if (events.isEmpty()) return null
    sequence = (sequence + 1) % MaxSequence
    val name = "$at-${sequence.toString().padStart(SequenceDigits, '0')}-${events.size}$Extension"
    val path = directory / name
    return try {
      files.createDirectories(directory)
      files.sink(path).buffer().use { sink ->
        sink.writeUtf8(WireJson.encodeToString(BatchHead.serializer(), head)).writeUtf8("\n")
        events.forEach { sink.writeUtf8(WireJson.encodeToString(QueuedEvent.serializer(), it)).writeUtf8("\n") }
      }
      refOf(name, files.metadataOrNull(path)?.size ?: 0)
    } catch (failure: IOException) {
      Log.d(failure) { "Could not write to the queue" }
      runCatching { files.delete(path) }
      null
    }
  }

  override fun read(ref: SegmentRef): Segment? =
    try {
      val lines =
        files
          .source(directory / ref.name)
          .buffer()
          .use { it.readUtf8() }
          .lineSequence()
          .iterator()
      val head =
        if (lines.hasNext()) {
          decode(
            lines.next(),
          ) { WireJson.decodeFromString(BatchHead.serializer(), it) }
        } else {
          null
        }
      head?.let {
        // A last line cut short, when the process was killed as it was written, is skipped.
        val events =
          lines.asSequence().mapNotNull { line ->
            decode(line) { WireJson.decodeFromString(QueuedEvent.serializer(), it) }
          }
        Segment(head, events.toList())
      }
    } catch (failure: IOException) {
      Log.d(failure) { "Could not read the queue" }
      null
    }

  override fun delete(ref: SegmentRef) {
    try {
      files.delete(directory / ref.name)
    } catch (failure: IOException) {
      Log.d(failure) { "Could not delete from the queue" }
    }
  }

  override fun clear() {
    try {
      files.deleteRecursively(directory)
    } catch (failure: IOException) {
      Log.d(failure) { "Could not empty the queue" }
    }
  }

  private fun refOf(
    name: String,
    bytes: Long,
  ): SegmentRef? =
    NameShape.matchEntire(name)?.destructured?.let { (at, _, events) ->
      SegmentRef(name = name, writtenAt = at.toLong(), events = events.toInt(), bytes = bytes)
    }

  private inline fun <T> decode(
    line: String,
    read: (String) -> T,
  ): T? =
    try {
      if (line.isBlank()) null else read(line)
    } catch (_: IllegalArgumentException) {
      // SerializationException is one: a line that is not what was written.
      null
    }

  private companion object {
    const val MaxSequence = 1_000_000
    const val SequenceDigits = 6
  }
}
