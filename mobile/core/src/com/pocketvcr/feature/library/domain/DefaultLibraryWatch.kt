package com.pocketvcr.feature.library.domain

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.library.LibraryAccess
import com.pocketvcr.core.domain.library.LibraryWatch
import com.pocketvcr.core.platform.files.VideoLibrary
import com.pocketvcr.core.platform.files.settledChanges
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.Flow

@ContributesBinding(AppScope::class)
@Inject
internal class DefaultLibraryWatch(
  private val library: VideoLibrary,
) : LibraryWatch {
  override fun access(): LibraryAccess = library.access()

  override fun changes(): Flow<Unit> = library.settledChanges()
}
