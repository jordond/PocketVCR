package com.pocketvcr.core.domain.tape.add

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.data.analytics.FakeAnalytics
import com.pocketvcr.core.data.tape.TapeRepository
import com.pocketvcr.core.model.analytics.AnalyticsEvent
import com.pocketvcr.core.model.analytics.CountBucket
import com.pocketvcr.core.model.analytics.DurationBucket
import com.pocketvcr.core.model.analytics.PickFrom
import com.pocketvcr.core.model.analytics.TapeEdit
import com.pocketvcr.core.model.library.LibraryAccess
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.tape
import com.pocketvcr.core.model.tape.video.VideoRef
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

private val Videos = arrayOf<VideoRef>(VideoRef.File("a.mp4"), VideoRef.File("b.mp4"), VideoRef.File("c.mp4"))

// Holds all the counter reads.
private class OneTape(
  private val held: Tape?,
  delegate: TapeRepository =
    com.pocketvcr.core.data.tape
      .FakeTapeRepository(),
) : TapeRepository by delegate {
  override fun tape(id: TapeId): Flow<Tape?> = flowOf(held?.takeIf { it.id == id })
}

class TapeCounterTest {
  private val analytics = FakeAnalytics()
  private val held = tape(*Videos, id = "t", length = 4.minutes)

  private fun TestScope.counter(
    tape: Tape? = held,
    access: LibraryAccess = LibraryAccess.Full,
  ) = tapeCounter(OneTape(tape), backgroundScope, analytics, access)

  @Test
  fun added_toANewTape_countsThePickAndTheTapeAsBucketsOnly() =
    runTest {
      counter().added(TapeId("t"), parts = null, created = true)
      runCurrent()

      assertEquals(
        listOf(
          AnalyticsEvent.VideosPicked(
            PickFrom.Grid,
            CountBucket.Few,
            DurationBucket.UnderHalfHour,
            hasPortrait = false,
          ),
          AnalyticsEvent.TapeCreated(CountBucket.Few),
        ),
        analytics.events,
      )
    }

  @Test
  fun added_whereTheSystemPickerIsTheWayIn_isFromThePicker() =
    runTest {
      counter(access = LibraryAccess.PickerOnly).added(TapeId("t"), parts = null, created = true)
      runCurrent()

      assertEquals(PickFrom.SystemPicker, analytics.all<AnalyticsEvent.VideosPicked>().single().source)
    }

  @Test
  fun added_toATapeThatWasThere_countsOnlyTheVideosThatWentOnAndAnEdit() =
    runTest {
      counter().added(TapeId("t"), parts = setOf(PartId("t-2")), created = false)
      runCurrent()

      assertEquals(
        listOf(
          AnalyticsEvent.VideosPicked(
            PickFrom.AddToTape,
            CountBucket.One,
            DurationBucket.UnderTenMinutes,
            hasPortrait = false,
          ),
          AnalyticsEvent.TapeEdited(TapeEdit.VideosAdded),
        ),
        analytics.events,
      )
    }

  @Test
  fun added_withAVideoThatStandsUpright_saysSo() =
    runTest {
      val upright =
        held.copy(
          parts =
            held.parts.mapIndexed { index, part ->
              if (index ==
                1
              ) {
                part.copy(displaySize = IntSize(1080, 1920))
              } else {
                part.copy(displaySize = IntSize(1920, 1080))
              }
            },
        )

      counter(upright).added(TapeId("t"), parts = null, created = true)
      runCurrent()

      assertTrue(analytics.all<AnalyticsEvent.VideosPicked>().single().hasPortrait)
    }

  @Test
  fun added_whenTheTapeIsGone_countsNothing() =
    runTest {
      counter(tape = null).added(TapeId("t"), parts = null, created = true)
      runCurrent()

      assertTrue(analytics.events.isEmpty())
    }
}
