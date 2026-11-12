package app.bekindrewind.core.domain.settings

import kotlinx.coroutines.flow.StateFlow

interface SettingsRepository {
  /** The settings now. They are the defaults until the stored ones have been read. */
  val settings: StateFlow<AppSettings>

  suspend fun update(block: (AppSettings) -> AppSettings)
}
