package app.bekindrewind.feature.settings.data

import app.bekindrewind.core.di.AppScope
import app.bekindrewind.core.domain.settings.AppSettings
import app.bekindrewind.core.domain.settings.SettingsRepository
import app.bekindrewind.core.platform.store.StoreFactory
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn

private const val StoreName = "settings"

/** The settings as one stored value, read once when the app starts and kept current after. */
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
@Inject
internal class DefaultSettingsRepository(
  stores: StoreFactory,
  scope: CoroutineScope,
) : SettingsRepository {
  private val store = stores.create(StoreName, AppSettings.serializer(), AppSettings())

  override val settings: StateFlow<AppSettings> = store.data.stateIn(scope, SharingStarted.Eagerly, AppSettings())

  override suspend fun stored(): AppSettings = store.data.first()

  override suspend fun update(block: (AppSettings) -> AppSettings) = store.update(block)
}
