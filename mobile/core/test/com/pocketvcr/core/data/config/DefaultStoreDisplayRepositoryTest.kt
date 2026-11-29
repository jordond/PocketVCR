package com.pocketvcr.core.data.config

import com.pocketvcr.core.model.config.PromoId
import com.pocketvcr.core.model.config.StoreDisplayState
import com.pocketvcr.core.platform.storage.MemoryPersistedFactory
import com.pocketvcr.core.platform.storage.UnreadablePersistedFactory
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DefaultStoreDisplayRepositoryTest {
  private val persisted = MemoryPersistedFactory()

  @Test
  fun dismissAndSee_promoIds_areRecorded() =
    runTest(UnconfinedTestDispatcher()) {
      val repository = DefaultStoreDisplayRepository(persisted, backgroundScope)

      repository.dismiss(PromoId("horror"))
      repository.see(listOf(PromoId("hi8"), PromoId("card")))

      assertEquals(
        StoreDisplayState(dismissed = setOf(PromoId("horror")), seen = setOf(PromoId("hi8"), PromoId("card"))),
        repository.state.value,
      )
    }

  @Test
  fun forget_afterRecording_isEmpty() =
    runTest(UnconfinedTestDispatcher()) {
      val repository = DefaultStoreDisplayRepository(persisted, backgroundScope)
      repository.dismiss(PromoId("horror"))
      repository.see(listOf(PromoId("hi8")))

      repository.forget()

      assertEquals(StoreDisplayState(), repository.state.value)
    }

  @Test
  fun state_beforeTheStoreIsRead_isNull() =
    runTest(UnconfinedTestDispatcher()) {
      assertNull(DefaultStoreDisplayRepository(UnreadablePersistedFactory, backgroundScope).state.value)
    }
}
