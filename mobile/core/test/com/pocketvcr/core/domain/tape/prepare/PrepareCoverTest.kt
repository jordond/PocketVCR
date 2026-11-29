package com.pocketvcr.core.domain.tape.prepare

import com.pocketvcr.core.platform.background.FakeBackgroundCovers
import com.pocketvcr.core.platform.background.FakeBackgroundCovers.Event.Progress
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class PrepareCoverTest {
  private val background = FakeBackgroundCovers()
  private val cover = PrepareCover(background, cancel = {})

  private fun progress() = background.events.filterIsInstance<Progress>()

  @Test
  fun report_aCountOfNothing_showsProgressThatIsANumber() =
    runTest {
      cover.report(0.5f) { CoverCount(done = 0, total = 0) }

      assertEquals(listOf(Progress(0.5f)), progress())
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

      assertEquals(listOf(Progress(1f)), progress())
    }
}
