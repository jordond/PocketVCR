package com.pocketvcr.core.ktx

import co.touchlab.kermit.LogWriter
import co.touchlab.kermit.Logger
import co.touchlab.kermit.Severity
import co.touchlab.kermit.StaticConfig
import kotlinx.coroutines.CancellationException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class NullOnFailureTest {
  private class Line(
    val severity: Severity,
    val message: String,
    val throwable: Throwable?,
  )

  private val lines = mutableListOf<Line>()
  private val log =
    Logger(
      StaticConfig(
        minSeverity = Severity.Verbose,
        logWriterList =
          listOf(
            object : LogWriter() {
              override fun log(
                severity: Severity,
                message: String,
                tag: String,
                throwable: Throwable?,
              ) {
                lines += Line(severity, message, throwable)
              }
            },
          ),
      ),
      tag = "Test",
    )

  @Test
  fun nullOnFailure_noFailure_givesTheValueAndLogsNothing() {
    assertEquals(1, nullOnFailure(log, "failed") { 1 })
    assertTrue(lines.isEmpty())
  }

  @Test
  fun nullOnFailure_failure_givesNullAndLogsAWarning() {
    val failure = IllegalStateException("broken")
    assertNull(nullOnFailure(log, "failed") { throw failure })
    assertEquals(Severity.Warn, lines.single().severity)
    assertEquals("failed", lines.single().message)
    assertSame(failure, lines.single().throwable)
  }

  @Test
  fun nullOnFailure_severity_isTheOneLogged() {
    nullOnFailure(log, "failed", Severity.Error) { error("broken") }
    assertEquals(Severity.Error, lines.single().severity)
  }

  @Test
  fun nullOnFailure_cancellation_isThrownOnAndNotLogged() {
    assertFailsWith<CancellationException> { nullOnFailure(log, "failed") { throw CancellationException("stop") } }
    assertTrue(lines.isEmpty())
  }

  @Test
  fun valueOnFailure_failure_givesWhatOnFailureMakesOfIt() {
    val value = valueOnFailure(log, "failed", onFailure = { it.message }) { error("broken") }
    assertEquals("broken", value)
    assertEquals(Severity.Warn, lines.single().severity)
  }
}
