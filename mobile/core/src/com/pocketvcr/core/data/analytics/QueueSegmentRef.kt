package com.pocketvcr.core.data.analytics

/**
 * Points at one file of the queue, named `<written at, epoch ms>-<sequence>-<events>.jsonl` so names
 * sort by age.
 */
internal data class QueueSegmentRef(
  val name: String,
  val writtenAt: Long,
  val events: Int,
  val bytes: Long,
)
