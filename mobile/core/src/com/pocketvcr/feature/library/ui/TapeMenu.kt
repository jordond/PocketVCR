package com.pocketvcr.feature.library.ui

/** What the tape menu offers. */
internal enum class TapeMenuItem { Play, Trim, AddVideos, OnThisTape, Edit, Export, Remove }

/**
 * The items for a tape that says [this] about its videos. A tape of one can be trimmed from here,
 * since its list is only itself, but not while its video is gone or still being made ready.
 */
internal fun TapeSummary.menu(): List<TapeMenuItem> =
  TapeMenuItem.entries.filter { it != TapeMenuItem.Trim || (videos == 1 && ready == 1) }
