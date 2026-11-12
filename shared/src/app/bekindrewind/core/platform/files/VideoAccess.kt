package app.bekindrewind.core.platform.files

import app.bekindrewind.core.di.AppScope
import app.bekindrewind.core.domain.tape.VideoRef
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides

/**
 * The app's access to a picked video. On Android it ends with the process unless the system is
 * asked to keep it, and a tape on the shelf has to open again after a relaunch.
 */
fun interface VideoAccess {
  /** Asks for access to [video] to outlive the process. It does nothing where access does not lapse. */
  fun keep(video: VideoRef)
}

internal expect fun platformVideoAccess(): VideoAccess

@BindingContainer
@ContributesTo(AppScope::class)
internal object VideoAccessModule {
  @Provides
  fun provideVideoAccess(): VideoAccess = platformVideoAccess()
}
