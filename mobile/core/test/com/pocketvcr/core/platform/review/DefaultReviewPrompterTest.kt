package com.pocketvcr.core.platform.review

import com.pocketvcr.core.SetClock
import com.pocketvcr.core.domain.analytics.AnalyticsEvent
import com.pocketvcr.core.domain.analytics.FakeAnalytics
import com.pocketvcr.core.domain.review.ReviewPolicy
import com.pocketvcr.core.domain.review.ReviewState
import com.pocketvcr.core.platform.store.MemoryStoreFactory
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant

private val Now = Instant.fromEpochMilliseconds(1_795_000_000_000)

/** One save short of asking: the next save passes every gate. */
private val OneSaveShort =
  ReviewState(
    saves = ReviewPolicy.MinSaves - 1,
    firstSaveAt =
      Now - ReviewPolicy.MinTimeSinceFirstSave,
  )

class DefaultReviewPrompterTest {
  private val stores = MemoryStoreFactory()
  private val store = stores.create(ReviewStoreName, ReviewState.serializer(), ReviewState())
  private val clock = SetClock(Now)
  private val analytics = FakeAnalytics()

  private suspend fun stored(): ReviewState = store.data.first()

  private suspend fun TestScope.prompter(state: ReviewState = OneSaveShort): Pair<DefaultReviewPrompter, List<Unit>> {
    store.update { state }
    val prompter = DefaultReviewPrompter(stores, clock, analytics, this)
    val requests = mutableListOf<Unit>()
    backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { prompter.requests.collect { requests += it } }
    return prompter to requests
  }

  @Test
  fun copySaved_countsIt_andStampsTheFirstSaveOnce() =
    runTest {
      val (prompter, _) = prompter(ReviewState())

      prompter.onCopySaved()
      advanceUntilIdle()
      clock.now = Now + 1.days
      prompter.onCopySaved()
      advanceUntilIdle()

      assertEquals(ReviewState(saves = 2, firstSaveAt = Now), stored())
    }

  @Test
  fun qualifyingSave_thenClose_asksOnceAfterTheDelay_andSpendsIt() =
    runTest {
      val (prompter, requests) = prompter()

      prompter.onCopySaved()
      prompter.onExportClosed()
      advanceTimeBy(ReviewPolicy.AfterCloseDelay - 1.milliseconds)
      runCurrent()
      assertEquals(0, requests.size)
      assertEquals(0, stored().promptCount)

      advanceTimeBy(1.milliseconds)
      runCurrent()

      assertEquals(1, requests.size)
      assertEquals(1, stored().promptCount)
      assertEquals(Now, stored().lastPromptAt)
      assertEquals(listOf<AnalyticsEvent>(AnalyticsEvent.ReviewPromptRequested), analytics.events)
    }

  @Test
  fun closeWithNothingReady_asksNothing() =
    runTest {
      val (prompter, requests) = prompter(ReviewState())

      prompter.onExportClosed()
      prompter.onCopySaved()
      prompter.onExportClosed()
      advanceUntilIdle()

      assertEquals(0, requests.size)
      assertEquals(0, stored().promptCount)
      assertEquals(emptyList(), analytics.events)
    }

  @Test
  fun secondCloseInTheSameSession_asksNothingMore() =
    runTest {
      val (prompter, requests) = prompter()
      prompter.onCopySaved()
      prompter.onExportClosed()
      advanceUntilIdle()

      clock.now = Now + ReviewPolicy.MinTimeBetweenPrompts + 1.days
      prompter.onCopySaved()
      prompter.onExportClosed()
      advanceUntilIdle()

      assertEquals(1, requests.size)
      assertEquals(1, stored().promptCount)
    }

  @Test
  fun automationRun_neverMakesAPromptReady() =
    runTest {
      val (prompter, requests) = prompter()
      prompter.setAutomation(true)

      prompter.onCopySaved()
      prompter.onExportClosed()
      advanceUntilIdle()

      assertEquals(0, requests.size)
      assertEquals(0, stored().promptCount)
    }

  @Test
  fun heldOff_asksNothingThisSession() =
    runTest {
      val (prompter, requests) = prompter()

      prompter.onCopySaved()
      prompter.holdOffThisSession()
      prompter.onCopySaved()
      prompter.onExportClosed()
      advanceUntilIdle()

      assertEquals(0, requests.size)
      assertEquals(0, stored().promptCount)
    }

  @Test
  fun appClosedBeforeTheScreenIsLeft_doesNotSpendThePrompt() =
    runTest {
      val (first, _) = prompter()
      first.onCopySaved()
      advanceUntilIdle()
      assertEquals(0, stored().promptCount)

      val (next, requests) = prompter(stored())
      next.onCopySaved()
      next.onExportClosed()
      advanceUntilIdle()

      assertEquals(1, requests.size)
      assertEquals(1, stored().promptCount)
    }
}
