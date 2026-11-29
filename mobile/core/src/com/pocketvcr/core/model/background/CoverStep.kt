package com.pocketvcr.core.model.background

/**
 * Counts [index] from 1, out of the [of] videos of a batch.
 */
internal data class CoverStep(
  val index: Int,
  val of: Int,
)
