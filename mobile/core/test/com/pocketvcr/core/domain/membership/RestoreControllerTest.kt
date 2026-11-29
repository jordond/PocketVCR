package com.pocketvcr.core.domain.membership

import com.pocketvcr.core.data.analytics.NoAnalytics
import com.pocketvcr.core.data.membership.FakeMembershipRepository
import com.pocketvcr.core.model.membership.RestoreNotice
import com.pocketvcr.core.model.membership.RestoreOutcome
import com.pocketvcr.core.model.membership.RestoreState
import com.pocketvcr.core.model.store.BillingFailure
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RestoreControllerTest {
  private val repository = FakeMembershipRepository()
  private val controller = RestoreController(repository, NoAnalytics)

  @Test
  fun restore_restored_isTrueWithNoNotice() =
    runTest {
      repository.restoreOutcome = FakeMembershipRepository.CardRestored

      assertTrue(controller.restore())
      assertEquals(RestoreState(), controller.state.value)
    }

  @Test
  fun restore_nothingToRestore_saysSo() =
    runTest {
      assertFalse(controller.restore())
      assertEquals(RestoreState(notice = RestoreNotice.NothingToRestore), controller.state.value)
    }

  @Test
  fun restore_failed_saysWhy() =
    runTest {
      repository.restoreOutcome = RestoreOutcome.Failed(BillingFailure.Network)

      assertFalse(controller.restore())
      assertEquals(RestoreState(notice = RestoreNotice.Failed(BillingFailure.Network)), controller.state.value)
    }

  @Test
  fun dismiss_afterANotice_clearsIt() =
    runTest {
      controller.restore()

      controller.dismiss()

      assertEquals(RestoreState(), controller.state.value)
    }
}
