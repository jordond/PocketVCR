package com.pocketvcr.core.domain.library

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.model.library.LibraryAccess
import com.pocketvcr.core.platform.library.VideoLibrary
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject

@ContributesBinding(AppScope::class)
@Inject
internal class DefaultLibraryGrant(
  private val library: VideoLibrary,
) : LibraryGrant {
  override fun access(): LibraryAccess = library.access()
}
