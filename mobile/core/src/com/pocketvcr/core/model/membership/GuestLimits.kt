package com.pocketvcr.core.model.membership

import com.pocketvcr.core.model.appicon.AppIcon
import com.pocketvcr.core.model.export.ExportQuality

internal object GuestLimits {
  val MaxQuality = ExportQuality.P1080
  val Icon = AppIcon.Rental
}

internal enum class Gate {
  Quality,
  Watermark,
  Icons,
  Text,

  // A members' pack: the case or the Gold deck.
  MembersPack,
}

internal fun Standing.allows(quality: ExportQuality): Boolean =
  isMember || quality.heightPx <= GuestLimits.MaxQuality.heightPx

internal fun Standing.allows(icon: AppIcon): Boolean = isMember || icon == GuestLimits.Icon

internal val Standing.watermarked: Boolean get() = !isMember

internal val Standing.allowsOwnText: Boolean get() = isMember
