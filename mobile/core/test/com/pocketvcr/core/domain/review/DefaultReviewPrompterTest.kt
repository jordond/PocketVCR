package com.pocketvcr.core.domain.review

import com.pocketvcr.core.data.analytics.FakeAnalytics
import com.pocketvcr.core.domain.export.FakeExportSession
import com.pocketvcr.core.model.analytics.AnalyticsEvent
import com.pocketvcr.core.model.export.ExportState
import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.review.ReviewPolicy
import com.pocketvcr.core.model.review.ReviewState
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.platform.storage.MemoryPersistedFactory
import com.pocketvcr.core.platform.storage.PersistedFactory
import com.pocketvcr.core.platform.storage.UnwritablePersistedFactory
import com.pocketvcr.testing.SetClock
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant

private val Now = Instant.fromEpochMilliseconds(1_795_000_000_000)

// The next save passes every gate.
private val OneSaveShort =
  ReviewState(
    saves = ReviewPolicy.MinSaves - 1,
    firstSaveAt =
      Now - ReviewPolicy.MinTimeSinceFirstSave,
  )

class DefaultReviewPrompterTest {
  private val persisted = MemoryPersistedFactory()
  private val store = persisted.create(ReviewFileName, ReviewState.serializer(), ReviewState())
  private val clock = SetClock(Now)
  private val analytics = FakeAnalytics()
  private val session = FakeExportSession()

  // Filled by a front that asks for every request it collects.
  private val asked = mutableListOf<Unit>()

  private suspend fun stored(): ReviewState = store.data.first()

  private suspend fun TestScope.prompter(
    state: ReviewState = OneSaveShort,
    inFront: Boolean = true,
    factory: PersistedFactory = persisted,
  ): DefaultReviewPrompter {
    store.update { state }
    val prompter = DefaultReviewPrompter(factory, clock, analytics, session, backgroundScope)
    if (inFront) front(prompter)
    runCurrent()
    return prompter
  }

  private fun TestScope.front(prompter: DefaultReviewPrompter) {
    backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
      prompter.requests.collect {
        asked += it
        prompter.onAsked()
      }
    }
  }

  // Runs everything due, past the delay after a close.
  private fun TestScope.settle() {
    advanceTimeBy(ReviewPolicy.AfterCloseDelay * 2)
    runCurrent()
  }

  private fun DefaultReviewPrompter.saveThenLeave() {
    onCopySaved(onScreen = true)
    onExportClosed()
  }

  @Test
  fun copySaved_countsIt_andStampsTheFirstSaveOnce() =
    runTest {
      val prompter = prompter(ReviewState())

      prompter.onCopySaved(onScreen = true)
      settle()
      clock.now = Now + 1.days
      prompter.onCopySaved(onScreen = true)
      settle()

      assertEquals(ReviewState(saves = 2, firstSaveAt = Now), stored())
    }

  @Test
  fun qualifyingSave_thenClose_asksOnceAfterTheDelayAndSpendsIt() =
    runTest {
      val prompter = prompter()

      prompter.saveThenLeave()
      advanceTimeBy(ReviewPolicy.AfterCloseDelay - 1.milliseconds)
      runCurrent()
      assertEquals(0, asked.size)

      advanceTimeBy(1.milliseconds)
      runCurrent()

      assertEquals(1, asked.size)
      assertEquals(1, stored().promptCount)
      assertEquals(Now, stored().lastPromptAt)
      assertEquals(listOf<AnalyticsEvent>(AnalyticsEvent.ReviewPromptRequested), analytics.events)
    }

  @Test
  fun closeWithNothingReady_asksNothing() =
    runTest {
      val prompter = prompter(ReviewState())

      prompter.onExportClosed()
      prompter.saveThenLeave()
      settle()

      assertEquals(0, asked.size)
      assertEquals(0, stored().promptCount)
      assertEquals(emptyList(), analytics.events)
    }

  @Test
  fun secondCloseInTheSameSession_asksNothingMore() =
    runTest {
      val prompter = prompter()
      prompter.saveThenLeave()
      settle()

      clock.now = Now + ReviewPolicy.MinTimeBetweenPrompts + 1.days
      prompter.saveThenLeave()
      settle()

      assertEquals(1, asked.size)
      assertEquals(1, stored().promptCount)
    }

  @Test
  fun atTheLifetimeCap_asksNothing() =
    runTest {
      val prompter = prompter(OneSaveShort.copy(promptCount = ReviewPolicy.MaxPrompts, lastPromptAt = Now - 365.days))

      prompter.saveThenLeave()
      settle()

      assertEquals(0, asked.size)
      assertEquals(ReviewPolicy.MaxPrompts, stored().promptCount)
    }

  @Test
  fun saveReportedAfterTheScreenWasLeft_countsButAsksNothing() =
    runTest {
      val prompter = prompter()

      prompter.onCopySaved(onScreen = false)
      prompter.onExportClosed()
      settle()

      assertEquals(ReviewPolicy.MinSaves, stored().saves)
      assertEquals(0, asked.size)
    }

  @Test
  fun automationRun_neverMakesAPromptReady() =
    runTest {
      val prompter = prompter()
      prompter.setAutomation(true)

      prompter.saveThenLeave()
      settle()

      assertEquals(0, asked.size)
      assertEquals(0, stored().promptCount)
    }

  @Test
  fun purchased_holdsItOffThisSession() =
    runTest {
      val prompter = prompter()

      prompter.onPurchased()
      runCurrent()
      prompter.saveThenLeave()
      settle()

      assertEquals(0, asked.size)
      assertEquals(0, stored().promptCount)
    }

  @Test
  fun exportFailed_holdsItOffThisSession() =
    runTest {
      val prompter = prompter()

      session.current.value = ExportState.Failed(TapeId("tape"), MediaError.Unreadable)
      runCurrent()
      prompter.saveThenLeave()
      settle()

      assertEquals(0, asked.size)
    }

  @Test
  fun appInTheBackgroundWhenRequested_dropsIt_andDoesNotSpendIt() =
    runTest {
      val prompter = prompter(inFront = false)

      prompter.saveThenLeave()
      settle()
      front(prompter)
      runCurrent()

      assertEquals(0, asked.size)
      assertEquals(0, stored().promptCount)
      assertEquals(emptyList(), analytics.events)
    }

  @Test
  fun appClosedBeforeTheScreenIsLeft_doesNotSpendThePrompt() =
    runTest {
      val first = prompter()
      first.onCopySaved(onScreen = true)
      settle()
      assertEquals(0, stored().promptCount)

      val next = prompter(stored())
      next.saveThenLeave()
      settle()

      assertEquals(1, asked.size)
      assertEquals(1, stored().promptCount)
    }

  @Test
  fun storeThatCannotBeWritten_asksNothingAndDoesNotThrow() =
    runTest {
      val prompter = prompter(factory = UnwritablePersistedFactory(MemoryPersistedFactory()))

      prompter.saveThenLeave()
      settle()

      assertEquals(0, asked.size)
    }
}
