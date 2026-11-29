package com.pocketvcr.core.data.analytics

/**
 * Keeps the queue on disk. Each write is a file of its own in JSON lines, the batch's head first and
 * then at most [PipelineLimits.Batch] events. An accepted batch is one file deleted, and nothing is
 * ever rewritten. Every failure here loses events and is otherwise ignored.
 */
internal interface QueueSegments {
  /**
   * Gives every segment, oldest first.
   */
  fun list(): List<QueueSegmentRef>

  /**
   * Gives null when the segment could not be written.
   */
  fun write(
    head: BatchHead,
    events: List<QueuedEvent>,
    at: Long,
  ): QueueSegmentRef?

  /**
   * Gives null when the head cannot be read. Any other line that cannot be read is skipped.
   */
  fun read(ref: QueueSegmentRef): QueueSegment?

  fun delete(ref: QueueSegmentRef)

  fun clear()
}
