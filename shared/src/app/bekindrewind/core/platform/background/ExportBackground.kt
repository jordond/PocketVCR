package app.bekindrewind.core.platform.background

import app.bekindrewind.core.di.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides

/**
 * What an export tells the platform so that it can carry on when the app goes to the background
 *. Each call may come from any thread, and none of them throws.
 */
interface ExportBackground {
  /** [cancel] stops the export, and may be called from any thread. */
  fun begin(
    name: String,
    cancel: () -> Unit,
  )

  fun progress(fraction: Float)

  /** The export ended, however it ended. It does nothing when no export is running. */
  fun end()
}

internal object NoExportBackground : ExportBackground {
  override fun begin(
    name: String,
    cancel: () -> Unit,
  ) = Unit

  override fun progress(fraction: Float) = Unit

  override fun end() = Unit
}

internal expect fun platformExportBackground(): ExportBackground

@BindingContainer
@ContributesTo(AppScope::class)
internal object ExportBackgroundModule {
  @Provides
  fun provideExportBackground(): ExportBackground = platformExportBackground()
}
