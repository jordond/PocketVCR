package com.pocketvcr.core.model.library

import androidx.compose.runtime.Immutable

/**
 * Lists the device's videos newest first, as far as they have been paged in.
 */
@Immutable
internal data class PagedVideos(
  val phase: PagePhase = PagePhase.Loading,
  val slow: Boolean = false,
  val access: LibraryAccess = LibraryAccess.Full,
  val videos: List<DeviceVideo> = emptyList(),
  // How many videos the library holds, of which `videos` are the first.
  val total: Int = 0,
)
