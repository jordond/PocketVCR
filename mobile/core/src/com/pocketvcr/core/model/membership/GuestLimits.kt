package com.pocketvcr.core.model.membership

import com.pocketvcr.core.model.appicon.AppIcon
import com.pocketvcr.core.model.export.ExportQuality

internal object GuestLimits {
  const val ShelfVideos = 6
  val MaxQuality = ExportQuality.P1080
  val Icon = AppIcon.Rental
}

internal enum class Gate {
  Shelf,
  Quality,
  Watermark,
  Icons,
  Text,

  // A members' pack: the case or the Gold deck.
  MembersPack,
}

/**
 * Counts [videosOnShelf] as every video on every tape, a video on two tapes twice. A shelf over the limit
 * keeps its videos.
 */
internal fun Standing.canAdd(
  videosOnShelf: Int,
  adding: Int,
): Boolean = mostOnShelf?.let { videosOnShelf + adding <= it } ?: true

/**
 * Gives null for a member, whose shelf has no limit.
 */
internal val Standing.mostOnShelf: Int? get() = if (isMember) null else GuestLimits.ShelfVideos

/**
 * Gives null for a member. For a guest, gives the limit, or [heldBefore] when that was more, since a shelf
 * over the limit keeps its videos. What was added since the removal is what an Undo has no room for.
 */
internal fun Standing.mostAfterUndo(heldBefore: Int): Int? = mostOnShelf?.let { maxOf(it, heldBefore) }

internal fun Standing.allows(quality: ExportQuality): Boolean =
  isMember || quality.heightPx <= GuestLimits.MaxQuality.heightPx

internal fun Standing.allows(icon: AppIcon): Boolean = isMember || icon == GuestLimits.Icon

internal val Standing.watermarked: Boolean get() = !isMember

internal val Standing.allowsOwnText: Boolean get() = isMember
