package app.bekindrewind.core.platform.media

import androidx.compose.ui.unit.IntSize
import kotlin.math.ceil

private const val SlotWidthPx = 480
private const val SlotHeightPx = 360

/**
 * How high a label picture of a video of [video]'s size has to be to fill the sleeve's 4:3 slot
 * without being stretched. The slot crops, so a video narrower than 4:3 needs more height than
 * the slot has.
 */
fun labelHeightPx(video: IntSize): Int {
  val widerThanSlot = video.width * SlotHeightPx >= video.height * SlotWidthPx
  if (widerThanSlot || video.width <= 0) return SlotHeightPx
  return ceil(SlotWidthPx.toDouble() * video.height / video.width).toInt()
}
