package com.pocketvcr.core.domain.membership

import com.pocketvcr.core.domain.appicon.AppIcon
import com.pocketvcr.core.domain.look.PictureShape
import com.pocketvcr.core.platform.media.ExportQuality

/** What a guest has. Everything else is the card's. */
object GuestLimits {
  const val ShelfTapes = 6
  val MaxQuality = ExportQuality.P720
  val Shape = PictureShape.Original
  val Icon = AppIcon.Rental
}

/** The places a guest meets a limit, each of which opens the members-only sheet. */
enum class Gate {
  Shelf,
  Quality,
  Watermark,
  Shape,
  Icons,
}

/** [count] is the number of tapes on the shelf now. A shelf over the limit keeps its tapes. */
fun Standing.canAddTape(count: Int): Boolean = isMember || count < GuestLimits.ShelfTapes

fun Standing.allows(quality: ExportQuality): Boolean = isMember || quality.heightPx <= GuestLimits.MaxQuality.heightPx

fun Standing.allows(shape: PictureShape): Boolean = isMember || shape == GuestLimits.Shape

fun Standing.allows(icon: AppIcon): Boolean = isMember || icon == GuestLimits.Icon

val Standing.watermarked: Boolean get() = !isMember
