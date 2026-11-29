package com.pocketvcr.core.data.analytics

internal data class QueueSegment(
  val head: BatchHead,
  val events: List<QueuedEvent>,
)
