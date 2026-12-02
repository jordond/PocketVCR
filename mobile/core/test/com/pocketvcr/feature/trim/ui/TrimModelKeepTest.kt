package com.pocketvcr.feature.trim.ui

import com.pocketvcr.core.data.analytics.FakeAnalytics
import com.pocketvcr.core.data.tape.TapeRepository
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.feature.trim.ui.TrimModel.Event
import com.pocketvcr.ui.trim.TrimTab
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * "Keep this part" writes the start to the video it was opened on and to no other, which is the
 * change the tape's list reads to offer the label again when it is the first video's.
 */
internal class TrimModelKeepTest : TrimModelTestBase() {
  @Test
  fun keep_firstVideosStartCut_writesTheFirstVideosStartOnly() =
    test {
      val made = shelve(count = 2)
      val model = open(made, index = 0, at = 20.seconds)
      model.stamp(TrimTab.Start)

      model.keep()
      runCurrent()

      assertEquals(20.seconds, part(made, 0).from)
      assertNull(part(made, 1).from)
    }

  @Test
  fun keep_aLaterVideosStartCut_leavesTheFirstVideoAsItWas() =
    test {
      val made = shelve(count = 2)
      val model = open(made, index = 1, at = 20.seconds)
      model.stamp(TrimTab.Start)

      model.keep()
      runCurrent()

      assertNull(part(made, 0).from)
      assertEquals(20.seconds, part(made, 1).from)
    }

  @Test
  fun keep_trimCannotBeWritten_saysSoCountsNothingAndStaysOnTheDraftToBeKeptAgain() =
    test {
      val made = shelve()
      val failing =
        object : TapeRepository by repository {
          override suspend fun setTrim(
            tape: TapeId,
            part: PartId,
            from: Duration?,
            to: Duration?,
          ) = error("disk full")
        }
      val analytics = FakeAnalytics()
      val model = open(made, at = 114.seconds, tapes = failing, analytics = analytics)
      val events = eventsOf(model)
      model.stamp(TrimTab.Start)

      model.keep()
      runCurrent()

      assertFalse(model.state.value.keeping)
      assertTrue(model.state.value.canKeep)
      assertEquals(listOf<Event>(Event.NotKept), events)
      assertTrue(analytics.events.isEmpty())
      assertNull(part(made).from)
    }
}
