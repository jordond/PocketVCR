package com.pocketvcr.core.model.export

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.model.tape.TapePart

/**
 * [bytes] and [freeBytes] are null until they are told, and when they cannot be.
 */
@Immutable
internal data class ExportEstimate(
  // Each fitted to its video as it is now.
  val laid: List<TapePart>,
  val bytes: Long? = null,
  val freeBytes: Long? = null,
)
