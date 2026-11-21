package com.pocketvcr.feature.config.data

import com.pocketvcr.core.domain.config.PromoId
import com.pocketvcr.core.domain.config.StoreDisplayState
import com.pocketvcr.core.platform.store.MemoryStoreFactory
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DefaultStoreDisplayRepositoryTest {
  private val stores = MemoryStoreFactory()

  @Test
  fun dismissAndSee_promoIds_areRecorded() =
    runTest(UnconfinedTestDispatcher()) {
      val repository = DefaultStoreDisplayRepository(stores, backgroundScope)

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
      val repository = DefaultStoreDisplayRepository(stores, backgroundScope)
      repository.dismiss(PromoId("horror"))
      repository.see(listOf(PromoId("hi8")))

      repository.forget()

      assertEquals(StoreDisplayState(), repository.state.value)
    }

  @Test
  fun state_beforeTheStoreIsRead_isNull() =
    runTest(UnconfinedTestDispatcher()) {
      assertNull(DefaultStoreDisplayRepository(UnreadStoreFactory, backgroundScope).state.value)
    }
}
