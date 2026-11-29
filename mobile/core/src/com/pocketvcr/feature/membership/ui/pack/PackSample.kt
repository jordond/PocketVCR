package com.pocketvcr.feature.membership.ui.pack

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import com.pocketvcr.core.model.tape.Tape

@Immutable
internal data class PackSample(
  /**
   * The newest tape on the shelf, or null for an empty shelf.
   */
  val tape: Tape? = null,
  val picture: ImageBitmap? = null,
  val split: FormatSplit? = null,
  /**
   * The page keeps their place while the tape or its pictures are being made.
   */
  val pending: Boolean = false,
)
