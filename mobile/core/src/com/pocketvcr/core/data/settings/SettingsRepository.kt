package com.pocketvcr.core.data.settings

import com.pocketvcr.core.model.settings.AppSettings
import kotlinx.coroutines.flow.StateFlow

internal interface SettingsRepository {
  /**
   * Gives the defaults until the stored settings have been read.
   */
  val settings: StateFlow<AppSettings>

  /**
   * Waits for the stored settings when they have not been read yet.
   */
  suspend fun stored(): AppSettings

  suspend fun update(block: (AppSettings) -> AppSettings)
}
