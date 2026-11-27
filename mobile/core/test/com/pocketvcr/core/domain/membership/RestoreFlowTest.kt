package com.pocketvcr.core.domain.membership

import com.pocketvcr.core.domain.analytics.NoAnalytics
import com.pocketvcr.core.domain.store.BillingFailure
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RestoreFlowTest {
  private val repository = FakeMembershipRepository()
  private val flow = RestoreFlow(repository, NoAnalytics)

  @Test
  fun restore_restored_isTrueWithNoNotice() =
    runTest {
      repository.restoreOutcome = FakeMembershipRepository.CardRestored

      assertTrue(flow.restore())
      assertEquals(RestoreState(), flow.state.value)
    }

  @Test
  fun restore_nothingToRestore_saysSo() =
    runTest {
      assertFalse(flow.restore())
      assertEquals(RestoreState(notice = RestoreNotice.NothingToRestore), flow.state.value)
    }

  @Test
  fun restore_failed_saysWhy() =
    runTest {
      repository.restoreOutcome = RestoreOutcome.Failed(BillingFailure.Network)

      assertFalse(flow.restore())
      assertEquals(RestoreState(notice = RestoreNotice.Failed(BillingFailure.Network)), flow.state.value)
    }

  @Test
  fun dismiss_afterANotice_clearsIt() =
    runTest {
      flow.restore()

      flow.dismiss()

      assertEquals(RestoreState(), flow.state.value)
    }
}
