package com.pocketvcr.feature.config.data

import com.pocketvcr.core.domain.config.Assignment
import com.pocketvcr.core.domain.config.FakeExperimentAttributes
import com.pocketvcr.core.domain.membership.FakeMembershipRepository
import com.pocketvcr.core.platform.store.MemoryStoreFactory
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

private val Keep = Assignment("flyer_after_tap", "keep")
private val PutAway = Assignment("flyer_after_tap", "put_away")
private val Button = Assignment("button", "foot")

class ExperimentReporterTest {
  private val stores = MemoryStoreFactory()
  private val attributes = FakeExperimentAttributes()

  private fun reporter(storeOpen: Boolean = true) =
    ExperimentReporter(stores, attributes, FakeMembershipRepository(storeOpen = storeOpen))

  @Test
  fun report_setsEachArmAsAnAttribute() =
    runTest {
      reporter().report(listOf(Keep, Button))

      assertEquals(listOf(mapOf("exp_flyer_after_tap" to "keep", "exp_button" to "foot")), attributes.sets)
    }

  @Test
  fun report_whenNothingChanged_setsNothingAgain_evenAfterARestart() =
    runTest {
      reporter().report(listOf(Keep, Button))

      reporter().report(listOf(Keep, Button))

      assertEquals(1, attributes.sets.size)
    }

  @Test
  fun report_aChangedVariant_overwritesItsAttributeOnly() =
    runTest {
      reporter().report(listOf(Keep, Button))

      reporter().report(listOf(PutAway, Button))

      assertEquals(mapOf("exp_flyer_after_tap" to "put_away"), attributes.sets.last())
    }

  @Test
  fun report_aDroppedExperiment_leavesItsAttribute_andComingBackInTheSameArmSetsNothing() =
    runTest {
      reporter().report(listOf(Keep, Button))

      reporter().report(listOf(Button))
      reporter().report(emptyList())
      reporter().report(listOf(Keep))

      assertEquals(1, attributes.sets.size)
    }

  @Test
  fun report_whereTheStoreIsClosed_setsNothing() =
    runTest {
      reporter(storeOpen = false).report(listOf(Keep))

      assertEquals(emptyList(), attributes.sets)
    }

  @Test
  fun report_beforeBillingIsConfigured_setsNothing_andSetsItOnceItIs() =
    runTest {
      attributes.ready = false
      reporter().report(listOf(Keep))
      assertEquals(emptyList(), attributes.sets)

      attributes.ready = true
      reporter().report(listOf(Keep))

      assertEquals(listOf(mapOf("exp_flyer_after_tap" to "keep")), attributes.sets)
    }
}
