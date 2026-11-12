package app.bekindrewind.core.domain.settings

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

class FakeSettingsRepository(
  initial: AppSettings = AppSettings(),
) : SettingsRepository {
  override val settings = MutableStateFlow(initial)

  /** What [stored] answers when it differs from [settings], as it does before the stored value is read. */
  var unread: AppSettings? = null

  override suspend fun stored(): AppSettings = unread ?: settings.value

  override suspend fun update(block: (AppSettings) -> AppSettings) = settings.update(block)
}
