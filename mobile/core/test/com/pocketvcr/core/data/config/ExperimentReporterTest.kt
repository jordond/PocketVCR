package com.pocketvcr.core.data.config

import com.pocketvcr.core.data.membership.FakeMembershipRepository
import com.pocketvcr.core.model.config.Assignment
import com.pocketvcr.core.model.config.ExperimentKey
import com.pocketvcr.core.model.config.ExperimentVariant
import com.pocketvcr.core.platform.billing.FakeExperimentAttributes
import com.pocketvcr.core.platform.storage.MemoryPersistedFactory
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

private val Keep = Assignment(ExperimentKey("flyer_after_tap"), ExperimentVariant("keep"))
private val PutAway = Assignment(ExperimentKey("flyer_after_tap"), ExperimentVariant("put_away"))
private val Button = Assignment(ExperimentKey("button"), ExperimentVariant("foot"))

class ExperimentReporterTest {
  private val persisted = MemoryPersistedFactory()
  private val attributes = FakeExperimentAttributes()

  private fun reporter(storeOpen: Boolean = true) =
    ExperimentReporter(persisted, attributes, FakeMembershipRepository(storeOpen = storeOpen))

  @Test
  fun report_setsEachArmAsAnAttribute() =
    runTest {
      reporter().report(listOf(Keep, Button))

      assertEquals(listOf(mapOf("exp_flyer_after_tap" to "keep", "exp_button" to "foot")), attributes.sets)
    }

  @Test
  fun report_whenNothingChanged_setsNothingAgainEvenAfterARestart() =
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
  fun report_aDroppedExperiment_leavesItsAttributeAndComingBackInTheSameArmSetsNothing() =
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
  fun report_beforeBillingIsConfigured_setsNothingAndSetsItOnceItIs() =
    runTest {
      attributes.ready = false
      reporter().report(listOf(Keep))
      assertEquals(emptyList(), attributes.sets)

      attributes.ready = true
      reporter().report(listOf(Keep))

      assertEquals(listOf(mapOf("exp_flyer_after_tap" to "keep")), attributes.sets)
    }
}
