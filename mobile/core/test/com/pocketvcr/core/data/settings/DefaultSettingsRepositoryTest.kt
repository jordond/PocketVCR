package com.pocketvcr.core.data.settings

import com.pocketvcr.core.model.look.TapeSpeed
import com.pocketvcr.core.model.settings.AppSettings
import com.pocketvcr.core.platform.storage.MemoryPersistedFactory
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class DefaultSettingsRepositoryTest {
  @Test
  fun settings_withNothingStored_areTheDefaults() =
    runTest(UnconfinedTestDispatcher()) {
      val repository = DefaultSettingsRepository(MemoryPersistedFactory(), backgroundScope)

      assertEquals(AppSettings(), repository.settings.value)
    }

  @Test
  fun update_changesTheSettingsAtOnce() =
    runTest(UnconfinedTestDispatcher()) {
      val repository = DefaultSettingsRepository(MemoryPersistedFactory(), backgroundScope)

      repository.update { it.copy(autoPlay = false, tapeSpeed = TapeSpeed.LP) }

      assertEquals(AppSettings(autoPlay = false, tapeSpeed = TapeSpeed.LP), repository.settings.value)
    }

  @Test
  fun settings_inASecondRepositoryOnTheSameStores_areWhatTheFirstStored() =
    runTest(UnconfinedTestDispatcher()) {
      val persisted = MemoryPersistedFactory()
      DefaultSettingsRepository(persisted, backgroundScope).update { it.copy(wear = 0.9f) }

      val second = DefaultSettingsRepository(persisted, backgroundScope)

      assertEquals(0.9f, second.settings.value.wear)
    }
}
