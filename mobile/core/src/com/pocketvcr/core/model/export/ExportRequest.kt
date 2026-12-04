package com.pocketvcr.core.model.export

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.model.look.PictureRatio
import com.pocketvcr.core.model.look.VhsLook
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.TapePart
import kotlin.time.Instant

/**
 * Holds the tape's [parts] as they were when the copy was asked for, trims included, and not the tape: the
 * copy outlives its screen, and the shelf can be edited while it runs.
 */
@Immutable
internal data class ExportRequest(
  val tape: TapeId,
  // Without its extension.
  val name: String,
  // The tape's date. The copy is dated with it, as its name is.
  val date: Instant,
  // A video that is gone has been left out.
  val parts: List<TapePart>,
  val frame: PictureRatio,
  val from: ExportFrom,
  val look: VhsLook,
  val quality: ExportQuality,
  val text: OnScreenText,
  val watermark: Boolean,
  // On only where the look has one: see TapeLeader.applies.
  val leader: Boolean,
)
