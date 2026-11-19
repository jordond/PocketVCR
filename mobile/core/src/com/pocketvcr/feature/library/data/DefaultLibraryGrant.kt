package com.pocketvcr.feature.library.data

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.library.LibraryAccess
import com.pocketvcr.core.domain.library.LibraryGrant
import com.pocketvcr.core.platform.files.VideoLibrary
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject

@ContributesBinding(AppScope::class)
@Inject
internal class DefaultLibraryGrant(
  private val library: VideoLibrary,
) : LibraryGrant {
  override fun access(): LibraryAccess = library.access()
}
