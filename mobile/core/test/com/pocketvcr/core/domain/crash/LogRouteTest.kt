package com.pocketvcr.core.domain.crash

import co.touchlab.kermit.Severity
import kotlin.test.Test
import kotlin.test.assertEquals

class LogRouteTest {
  @Test
  fun logRoute_verboseAndDebug_areDropped() {
    assertEquals(LogRoute.Drop, logRoute(Severity.Verbose, hasThrowable = true))
    assertEquals(LogRoute.Drop, logRoute(Severity.Debug, hasThrowable = false))
  }

  @Test
  fun logRoute_infoAndWarn_areBreadcrumbs_evenWithAThrowable() {
    assertEquals(LogRoute.Breadcrumb, logRoute(Severity.Info, hasThrowable = false))
    assertEquals(LogRoute.Breadcrumb, logRoute(Severity.Warn, hasThrowable = true))
  }

  @Test
  fun logRoute_errorWithAThrowable_isAnEvent() {
    assertEquals(LogRoute.Event, logRoute(Severity.Error, hasThrowable = true))
    assertEquals(LogRoute.Event, logRoute(Severity.Assert, hasThrowable = true))
  }

  @Test
  fun logRoute_errorWithoutAThrowable_isABreadcrumb() {
    assertEquals(LogRoute.Breadcrumb, logRoute(Severity.Error, hasThrowable = false))
  }
}
