package com.pocketvcr.core.model.tape.add

import androidx.compose.runtime.Immutable
import kotlin.time.Duration
import kotlin.time.Instant

/**
 * Holds what can be read of a video that was left off. Each is null when it cannot be told.
 */
@Immutable
internal data class LeftOffFacts(
  val length: Duration?,
  val recordedAt: Instant?,
)
