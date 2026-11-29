package com.pocketvcr.core.domain.library

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.model.library.LibraryAccess
import com.pocketvcr.core.platform.library.VideoLibrary
import com.pocketvcr.core.platform.library.settledChanges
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
