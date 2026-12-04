package com.pocketvcr.core.model.export

/**
 * Orders the qualities from the smallest, which callers rely on. [P2160] is offered only for a copy of one whole 4K
 * video: every other copy is laid from files no larger than 1080 on their short side.
 */
internal enum class ExportQuality(
  val heightPx: Int,
) {
  P480(480),
  P720(720),
  P1080(1080),
  P2160(2160),
  ;

  companion object {
    /**
     * Gives the qualities any copy can be made at, which leaves out [P2160].
     */
    val UpTo1080: List<ExportQuality> = entries.filter { it.heightPx <= P1080.heightPx }
  }
}
