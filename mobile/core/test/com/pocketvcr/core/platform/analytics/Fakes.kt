package com.pocketvcr.core.platform.analytics

import com.pocketvcr.core.platform.store.StoreBackup
import kotlinx.coroutines.CompletableDeferred

/** The queue in memory, with each segment's batch as it was written. */
internal class FakeSegments : Segments {
  val stored = linkedMapOf<SegmentRef, Segment>()
  var writes = 0
  var clears = 0
  var lists = 0

  /** When set, a write fails as a full disk would. */
  var failWrites = false

  val events: List<QueuedEvent> get() = stored.values.flatMap { it.events }

  override fun list(): List<SegmentRef> {
    lists += 1
    return stored.keys.toList()
  }

  override fun write(
    head: BatchHead,
    events: List<QueuedEvent>,
    at: Long,
  ): SegmentRef? {
    writes += 1
    if (failWrites) return null
    val ref =
      SegmentRef(
        name = "$at-$writes-${events.size}.jsonl",
        writtenAt = at,
        events = events.size,
        bytes =
          BytesAnEvent * events.size,
      )
    stored[ref] = Segment(head, events)
    return ref
  }

  override fun read(ref: SegmentRef): Segment? = stored[ref]

  override fun delete(ref: SegmentRef) {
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

/** Answers each batch with the next of [answers], and [SendAnswer.Stored] once they run out. */
internal class FakeSender(
  vararg answers: SendAnswer,
) : EventSender {
  val answers = ArrayDeque(answers.toList())
  val bodies = mutableListOf<String>()
  val erased = mutableListOf<String>()
  var eraseSucceeds = true

  /** Completed by a test to let a request that is in progress be answered. Null answers at once. */
  var gate: CompletableDeferred<Unit>? = null

  /** Requests that were cancelled while they waited at the [gate]. */
  var cancelled = 0

  override suspend fun send(body: String): SendAnswer {
    bodies += body
    try {
      gate?.await()
    } catch (cancelled: kotlin.coroutines.cancellation.CancellationException) {
      this.cancelled += 1
      throw cancelled
    }
    return answers.removeFirstOrNull() ?: SendAnswer.Stored
  }

  override suspend fun erase(install: String): Boolean {
    erased += install
    return eraseSucceeds
  }
}

internal class RecordedBackup : StoreBackup {
  val excluded = mutableListOf<String>()

  override fun exclude(name: String) {
    excluded += name
  }
}
