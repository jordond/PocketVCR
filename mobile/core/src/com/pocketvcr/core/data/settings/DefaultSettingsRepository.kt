package com.pocketvcr.core.data.settings

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.model.settings.AppSettings
import com.pocketvcr.core.platform.storage.PersistedFactory
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn

private const val FileName = "settings"

@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
@Inject
internal class DefaultSettingsRepository(
  persisted: PersistedFactory,
  scope: CoroutineScope,
) : SettingsRepository {
  private val store = persisted.create(FileName, AppSettings.serializer(), AppSettings())

  override val settings: StateFlow<AppSettings> = store.data.stateIn(scope, SharingStarted.Eagerly, AppSettings())

  override suspend fun stored(): AppSettings = store.data.first()

  override suspend fun update(block: (AppSettings) -> AppSettings) {
    store.update(block)
  }
}
