package app.bekindrewind.core.domain.settings

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

class FakeSettingsRepository(
  initial: AppSettings = AppSettings(),
) : SettingsRepository {
  override val settings = MutableStateFlow(initial)

  override suspend fun update(block: (AppSettings) -> AppSettings) = settings.update(block)
}
