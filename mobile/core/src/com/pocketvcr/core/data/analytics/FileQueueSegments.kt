package com.pocketvcr.core.data.analytics

import co.touchlab.kermit.Logger
import co.touchlab.kermit.Severity
import com.pocketvcr.core.ktx.nullOnFailure
import okio.FileSystem
import okio.IOException
import okio.Path
import okio.buffer
import okio.use

private val Log = Logger.withTag("Analytics")

internal const val UsageQueueDirectory = "usage_counts"

private const val Extension = ".jsonl"
private val NameShape = Regex("^(\\d{1,15})-(\\d{1,6})-(\\d{1,3})\\$Extension$")

internal class FileQueueSegments(
  private val files: FileSystem,
  private val directory: Path,
) : QueueSegments {
  private var sequence = 0

  override fun list(): List<QueueSegmentRef> =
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
  ): QueueSegmentRef? {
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
      nullOnFailure(Log, "Could not delete a part-written segment", Severity.Debug) { files.delete(path) }
      null
    }
  }

  override fun read(ref: QueueSegmentRef): QueueSegment? =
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
        QueueSegment(head, events.toList())
      }
    } catch (failure: IOException) {
      Log.d(failure) { "Could not read the queue" }
      null
    }

  override fun delete(ref: QueueSegmentRef) {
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
  ): QueueSegmentRef? =
    NameShape.matchEntire(name)?.destructured?.let { (at, _, events) ->
      QueueSegmentRef(name = name, writtenAt = at.toLong(), events = events.toInt(), bytes = bytes)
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
