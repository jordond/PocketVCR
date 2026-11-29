package com.pocketvcr.core.model.crash

import co.touchlab.kermit.Severity
import kotlin.test.Test
import kotlin.test.assertEquals

class LogDestinationTest {
  @Test
  fun logDestination_verboseAndDebug_areDropped() {
    assertEquals(LogDestination.Drop, logDestination(Severity.Verbose, hasThrowable = true))
    assertEquals(LogDestination.Drop, logDestination(Severity.Debug, hasThrowable = false))
  }

  @Test
  fun logDestination_infoAndWarn_areBreadcrumbsEvenWithAThrowable() {
    assertEquals(LogDestination.Breadcrumb, logDestination(Severity.Info, hasThrowable = false))
    assertEquals(LogDestination.Breadcrumb, logDestination(Severity.Warn, hasThrowable = true))
  }

  @Test
  fun logDestination_errorWithAThrowable_isAnEvent() {
    assertEquals(LogDestination.Event, logDestination(Severity.Error, hasThrowable = true))
    assertEquals(LogDestination.Event, logDestination(Severity.Assert, hasThrowable = true))
  }

  @Test
  fun logDestination_errorWithoutAThrowable_isABreadcrumb() {
    assertEquals(LogDestination.Breadcrumb, logDestination(Severity.Error, hasThrowable = false))
  }
}
