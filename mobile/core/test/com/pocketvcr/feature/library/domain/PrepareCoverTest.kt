package com.pocketvcr.feature.library.domain

import com.pocketvcr.core.platform.background.FakeExportBackground
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class PrepareCoverTest {
  private val background = FakeExportBackground()
  private val cover = PrepareCover(background, cancel = {})

  private fun progress() = background.events.filter { it.startsWith("progress") }

  @Test
  fun report_aCountOfNothing_showsProgressThatIsANumber() =
    runTest {
      cover.report(0.5f) { CoverCount(done = 0, total = 0) }

      assertEquals(listOf("progress 0.5"), progress())
    }

  @Test
  fun report_aFractionThatIsNoNumber_showsNoProgress() =
    runTest {
      cover.report(Float.NaN) { CoverCount(done = 0, total = 2) }
      cover.report(Float.POSITIVE_INFINITY) { CoverCount(done = 0, total = 2) }

      assertEquals(emptyList(), progress())
    }

  @Test
  fun report_moreDoneThanCounted_isHeldToTheEnd() =
    runTest {
      cover.report(1f) { CoverCount(done = 3, total = 2) }

      assertEquals(listOf("progress 1.0"), progress())
    }
}
