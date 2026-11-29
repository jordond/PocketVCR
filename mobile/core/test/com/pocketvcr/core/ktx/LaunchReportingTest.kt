package com.pocketvcr.core.ktx

import co.touchlab.kermit.Logger
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class LaunchReportingTest {
  private val log = Logger.withTag("LaunchReportingTest")

  @Test
  fun launchReporting_blockFails_runsOnFailureAndTheScopeGoesOn() =
    runTest {
      var failures = 0

      val job = backgroundScope.launchReporting(log, "failed", onFailure = { failures++ }) { error("disk full") }
      runCurrent()

      assertEquals(1, failures)
      assertTrue(job.isCompleted && !job.isCancelled)
      assertTrue(backgroundScope.coroutineContext[Job]!!.isActive)
    }

  @Test
  fun launchReporting_blockSucceeds_runsNoOnFailure() =
    runTest {
      var failures = 0

      backgroundScope.launchReporting(log, "failed", onFailure = { failures++ }) { }
      runCurrent()

      assertEquals(0, failures)
    }

  @Test
  fun launchReporting_cancelled_isNoFailure() =
    runTest {
      var failures = 0
      val never = CompletableDeferred<Unit>()

      val job = backgroundScope.launchReporting(log, "failed", onFailure = { failures++ }) { never.await() }
      runCurrent()
      job.cancel()
      runCurrent()

      assertEquals(0, failures)
      assertTrue(job.isCancelled)
    }
}
