package com.pocketvcr.core.domain.membership

import com.pocketvcr.core.domain.appicon.AppIcon
import com.pocketvcr.core.domain.look.PictureShape
import com.pocketvcr.core.platform.media.ExportQuality

/** What a guest has. Everything else is the card's. */
object GuestLimits {
  const val ShelfVideos = 6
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

/**
 * [videosOnShelf] counts every video on every tape, a video on two tapes twice. A shelf over the
 * limit keeps its videos.
 */
fun Standing.canAdd(
  videosOnShelf: Int,
  adding: Int,
): Boolean = mostOnShelf?.let { videosOnShelf + adding <= it } ?: true

/** The most videos the shelf may come to hold, null for a member, whose shelf has no limit. */
val Standing.mostOnShelf: Int? get() = if (isMember) null else GuestLimits.ShelfVideos

/**
 * The most videos an Undo may bring the shelf to, null for a member: a guest's limit, or
 * what the shelf held before the removal ([heldBefore]) when that was more, since a shelf over the
 * limit keeps its videos. What was added since the removal is what an Undo has no room for.
 */
fun Standing.mostAfterUndo(heldBefore: Int): Int? = mostOnShelf?.let { maxOf(it, heldBefore) }

fun Standing.allows(quality: ExportQuality): Boolean = isMember || quality.heightPx <= GuestLimits.MaxQuality.heightPx

fun Standing.allows(shape: PictureShape): Boolean = isMember || shape == GuestLimits.Shape

fun Standing.allows(icon: AppIcon): Boolean = isMember || icon == GuestLimits.Icon

val Standing.watermarked: Boolean get() = !isMember
