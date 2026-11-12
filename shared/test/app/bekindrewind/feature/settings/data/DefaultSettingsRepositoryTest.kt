package app.bekindrewind.feature.settings.data

import app.bekindrewind.core.domain.look.TapeSpeed
import app.bekindrewind.core.domain.settings.AppSettings
import app.bekindrewind.core.platform.store.MemoryStoreFactory
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class DefaultSettingsRepositoryTest {
  @Test
  fun settings_withNothingStored_areTheDefaults() =
    runTest(UnconfinedTestDispatcher()) {
      val repository = DefaultSettingsRepository(MemoryStoreFactory(), backgroundScope)

      assertEquals(AppSettings(), repository.settings.value)
    }

  @Test
  fun update_changesTheSettingsAtOnce() =
    runTest(UnconfinedTestDispatcher()) {
      val repository = DefaultSettingsRepository(MemoryStoreFactory(), backgroundScope)

      repository.update { it.copy(autoPlay = false, tapeSpeed = TapeSpeed.LP) }

      assertEquals(AppSettings(autoPlay = false, tapeSpeed = TapeSpeed.LP), repository.settings.value)
    }

  @Test
  fun settings_inASecondRepositoryOnTheSameStores_areWhatTheFirstStored() =
    runTest(UnconfinedTestDispatcher()) {
      val stores = MemoryStoreFactory()
      DefaultSettingsRepository(stores, backgroundScope).update { it.copy(wear = 0.9f) }

      val second = DefaultSettingsRepository(stores, backgroundScope)

      assertEquals(0.9f, second.settings.value.wear)
    }
}
