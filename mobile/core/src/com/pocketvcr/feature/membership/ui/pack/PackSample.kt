package com.pocketvcr.feature.membership.ui.pack

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import com.pocketvcr.core.data.tape.TapeRepository
import com.pocketvcr.core.domain.tape.play.SettleFrame
import com.pocketvcr.core.model.tape.Tape
import kotlinx.coroutines.flow.first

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

/**
 * Gives the newest tape on the shelf in its frame, its first video's shape once that is known, or null for an empty
 * shelf. A sample is drawn in it.
 */
internal suspend fun TapeRepository.newestForSample(settleFrame: SettleFrame): Tape? =
  tapes.first().firstOrNull()?.let { settleFrame(it) }
