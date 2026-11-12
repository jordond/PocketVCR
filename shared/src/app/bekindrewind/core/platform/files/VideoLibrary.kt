package app.bekindrewind.core.platform.files

import app.bekindrewind.core.di.AppScope
import app.bekindrewind.core.domain.library.LibraryAccess
import app.bekindrewind.core.domain.library.VideoPage
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.emptyFlow
import kotlin.time.Duration.Companion.milliseconds

/** The videos on the device that the app may list. */
interface VideoLibrary {
  /** Cheap; read again each time the screen resumes. */
  fun access(): LibraryAccess

  /** Emits when the set of videos or the grant changes. */
  val changes: Flow<Unit>

  /** Newest first. */
  suspend fun page(
    offset: Int,
    size: Int,
  ): VideoPage
}

/** One emission for a burst of changes, since a photo library change arrives once for each photo. */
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

internal expect fun platformVideoLibrary(): VideoLibrary

@BindingContainer
@ContributesTo(AppScope::class)
internal object VideoLibraryModule {
  @Provides
  @SingleIn(AppScope::class)
  fun provideVideoLibrary(): VideoLibrary = platformVideoLibrary()
}
