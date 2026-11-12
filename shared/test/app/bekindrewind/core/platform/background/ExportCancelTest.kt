package app.bekindrewind.core.platform.background

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ExportCancelTest {
  private val first = {}
  private val newer = {}

  @Test
  fun shouldCancelExport_sameExportRunning_cancels() {
    assertTrue(shouldCancelExport(first, first))
  }

  @Test
  fun shouldCancelExport_newerExportRunning_doesNotCancel() {
    assertFalse(shouldCancelExport(first, newer))
  }

  @Test
  fun shouldCancelExport_noExportRunning_doesNotCancel() {
    assertFalse(shouldCancelExport(first, null))
  }
}
