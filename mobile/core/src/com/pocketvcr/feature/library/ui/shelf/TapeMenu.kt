package com.pocketvcr.feature.library.ui.shelf

import com.pocketvcr.feature.library.ui.common.TapeSummary

internal enum class TapeMenuItem { Play, Trim, AddVideos, OnThisTape, Edit, Export, Remove }

/**
 * Offers Trim for a tape of one, since its list is only itself, but not while its video is gone or
 * still being made ready.
 */
internal fun TapeSummary.menu(): List<TapeMenuItem> =
  TapeMenuItem.entries.filter { it != TapeMenuItem.Trim || (videos == 1 && ready == 1) }
