package com.pocketvcr.core.model.review

import kotlinx.serialization.Serializable
import kotlin.time.Instant

@Serializable
internal data class ReviewState(
  // Copies saved to the gallery or to a file.
  val saves: Int = 0,
  val firstSaveAt: Instant? = null,
  val promptCount: Int = 0,
  val lastPromptAt: Instant? = null,
)
