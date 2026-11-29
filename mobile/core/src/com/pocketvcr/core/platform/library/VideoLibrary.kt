package com.pocketvcr.core.platform.library

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.di.IoDispatcher
import com.pocketvcr.core.model.library.LibraryAccess
import com.pocketvcr.core.model.library.VideoPage
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.emptyFlow
import kotlin.time.Duration.Companion.milliseconds

internal interface VideoLibrary {
  /**
   * Cheap, and read again each time the screen resumes.
   */
  fun access(): LibraryAccess

  val changes: Flow<Unit>

  /**
   * Newest first.
   */
  suspend fun page(
    offset: Int,
    size: Int,
  ): VideoPage
}

/**
 * A photo library change arrives once for each photo.
 */
@OptIn(FlowPreview::class)
internal fun VideoLibrary.settledChanges(): Flow<Unit> = changes.debounce(ChangeSettle)

internal val ChangeSettle = 500.milliseconds

internal object NoVideoLibrary : VideoLibrary {
  override fun access(): LibraryAccess = LibraryAccess.PickerOnly

  override val changes: Flow<Unit> = emptyFlow()

  override suspend fun page(
    offset: Int,
    size: Int,
  ): VideoPage = VideoPage(emptyList(), total = 0)
}

internal expect fun platformVideoLibrary(io: CoroutineDispatcher): VideoLibrary

@BindingContainer
@ContributesTo(AppScope::class)
internal object VideoLibraryBindings {
  @Provides
  @SingleIn(AppScope::class)
  fun provideVideoLibrary(
    @IoDispatcher io: CoroutineDispatcher,
  ): VideoLibrary = platformVideoLibrary(io)
}
