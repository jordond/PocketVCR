package com.pocketvcr.core.data.analytics

internal class FakeQueueSegments : QueueSegments {
  val stored = linkedMapOf<QueueSegmentRef, QueueSegment>()
  var writes = 0
  var clears = 0
  var lists = 0

  var failWrites = false

  val events: List<QueuedEvent> get() = stored.values.flatMap { it.events }

  override fun list(): List<QueueSegmentRef> {
    lists += 1
    return stored.keys.toList()
  }

  override fun write(
    head: BatchHead,
    events: List<QueuedEvent>,
    at: Long,
  ): QueueSegmentRef? {
    writes += 1
    if (failWrites) return null
    val ref =
      QueueSegmentRef(
        name = "$at-$writes-${events.size}.jsonl",
        writtenAt = at,
        events = events.size,
        bytes =
          BytesAnEvent * events.size,
      )
    stored[ref] = QueueSegment(head, events)
    return ref
  }

  override fun read(ref: QueueSegmentRef): QueueSegment? = stored[ref]

  override fun delete(ref: QueueSegmentRef) {
    stored.remove(ref)
  }

  override fun clear() {
    clears += 1
    stored.clear()
  }

  companion object {
    const val BytesAnEvent = 200L
  }
}
