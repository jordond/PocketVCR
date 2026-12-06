package com.pocketvcr.core.data.settings

import com.pocketvcr.core.model.settings.AppSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

internal class FakeSettingsRepository(
  initial: AppSettings = AppSettings(),
) : SettingsRepository {
  override val settings = MutableStateFlow(initial)

  /**
   * Gives [stored] its own answer, which differs from [settings] as it does before the stored value is
   * read.
   */
  var unread: AppSettings? = null

  override suspend fun stored(): AppSettings = unread ?: settings.value

  /** Makes [update] throw, as a write to a full disk does. */
  var failing = false

  override suspend fun update(block: (AppSettings) -> AppSettings) {
    check(!failing) { "Could not write the settings" }
    settings.update(block)
  }
}
