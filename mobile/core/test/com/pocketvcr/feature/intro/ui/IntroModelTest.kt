package com.pocketvcr.feature.intro.ui

import androidx.lifecycle.viewModelScope
import com.pocketvcr.core.data.analytics.FakeAnalytics
import com.pocketvcr.core.data.analytics.FakeUsageCounts
import com.pocketvcr.core.data.settings.FakeSettingsRepository
import com.pocketvcr.core.model.analytics.AnalyticsEvent
import com.pocketvcr.core.model.settings.AppSettings
import com.pocketvcr.testing.ModelTest
import com.pocketvcr.testing.collected
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class IntroModelTest : ModelTest() {
  private val repository = FakeSettingsRepository(AppSettings(introSeen = false))
  private var usageCounts = FakeUsageCounts()
  private val analytics = FakeAnalytics()

  private fun TestScope.model() = IntroModel(repository, usageCounts, analytics, backgroundScope)

  @Test
  fun finish_lastCard_storesIntroSeen() =
    test {
      model().finish(card = 2)
      runCurrent()

      assertTrue(repository.settings.value.introSeen)
    }

  @Test
  fun opened_withoutLeaving_leavesIntroUnseen() =
    test {
      model()
      runCurrent()

      assertFalse(repository.settings.value.introSeen)
    }

  @Test
  fun skip_anyCard_marksSeenAndLeaves() =
    test {
      val model = model()
      val events = collected(model.events)

      model.skip(card = 1)
      runCurrent()

      assertTrue(repository.settings.value.introSeen)
      assertEquals(listOf<IntroModel.Event>(IntroModel.Event.Leave), events)
    }

  @Test
  fun skip_tappedTwice_countsAndLeavesOnce() =
    test {
      val model = model()
      val events = collected(model.events)

      model.skip(card = 0)
      runCurrent()
      model.skip(card = 0)
      runCurrent()

      assertTrue(repository.settings.value.introSeen)
      assertEquals(listOf<IntroModel.Event>(IntroModel.Event.Leave), events)
      assertEquals(1, analytics.all<AnalyticsEvent.IntroFinished>().size)
    }

  @Test
  fun finish_scopeCancelledAtOnce_stillStores() =
    test {
      val model = model()

      model.finish(card = 2)
      model.viewModelScope.cancel()
      runCurrent()

      assertTrue(repository.settings.value.introSeen)
    }

  @Test
  fun finish_lastCard_marksSeenAndLeaves() =
    test {
      val model = model()
      val events = collected(model.events)

      model.finish(card = IntroCard.entries.lastIndex)
      runCurrent()

      assertTrue(repository.settings.value.introSeen)
      assertEquals(listOf<IntroModel.Event>(IntroModel.Event.Leave), events)
    }

  @Test
  fun finish_fromTheLastCard_countsTheIntroAsCompleted() =
    test {
      model().finish(card = 2)

      assertEquals(
        listOf<AnalyticsEvent>(AnalyticsEvent.IntroFinished(completed = true, lastCard = 2, replay = false)),
        analytics.events,
      )
    }

  @Test
  fun skip_countsTheIntroAsSkippedFromItsCard() =
    test {
      model().skip(card = 1)

      assertEquals(
        listOf<AnalyticsEvent>(AnalyticsEvent.IntroFinished(completed = false, lastCard = 1, replay = false)),
        analytics.events,
      )
    }

  @Test
  fun noticeSeen_marksTheNoticeShown_once() =
    test {
      val model = model()
      assertFalse(usageCounts.noticeShown.value)

      model.noticeSeen()
      runCurrent()

      assertTrue(usageCounts.noticeShown.value)
    }

  @Test
  fun setUsageCounts_onTheLastCard_turnsTheSwitch() =
    test {
      val model = model()

      model.setUsageCounts(false)
      runCurrent()

      assertFalse(usageCounts.on.value)
      assertEquals(false, model.state.value.usageCounts)
    }

  @Test
  fun setUsageCounts_toggledQuickly_endsOnTheLastChoice() =
    test {
      val model = model()

      model.setUsageCounts(false)
      model.setUsageCounts(true)
      model.setUsageCounts(false)
      runCurrent()

      assertFalse(usageCounts.on.value)
    }

  @Test
  fun usageCounts_whereNothingIsCounted_leavesTheNoticeOut() =
    test {
      usageCounts = FakeUsageCounts(available = false)

      assertNull(model().state.value.usageCounts)
    }
}
