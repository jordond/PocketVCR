package com.pocketvcr.feature.player.ui.components

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.model.look.TapeFormat
import com.pocketvcr.core.model.look.TapeSpeed

@Immutable
internal data class PlayerOsd(
  /**
   * Read while composing the counter alone, so a count leaves the rest of the television as it is.
   */
  val readout: () -> String,
  val tapeSpeed: TapeSpeed,
  val format: TapeFormat,
  val visible: Boolean,
  val displayAlways: Boolean,
  val speedShown: Boolean,
  val searchRate: Float?,
  /**
   * Counting from 0, or null outside an index wind. Takes the transport word's place.
   */
  val indexing: Int? = null,
  val tracking: Float,
  val trackingShown: Boolean,
  val stamp: String? = null,
  /**
   * Within its second, for a deck that counts in frames. Read while composing the counter alone.
   */
  val frame: () -> Int = { 0 },
  val zoomShown: Boolean = false,
  val zoomOn: Boolean = false,
)
