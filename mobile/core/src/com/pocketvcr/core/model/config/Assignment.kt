package com.pocketvcr.core.model.config

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

/**
 * Reports the arm the server put this install in. The app does no bucketing.
 */
@Immutable
@Serializable
internal data class Assignment(
  val key: ExperimentKey,
  val variant: ExperimentVariant,
)
