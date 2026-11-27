package com.pocketvcr.feature.library.ui

import com.pocketvcr.core.domain.analytics.AnalyticsEvent
import com.pocketvcr.core.domain.analytics.FakeUsageCounts
import com.pocketvcr.core.domain.analytics.StoreDoor
import com.pocketvcr.core.domain.settings.AppSettings
import com.pocketvcr.core.domain.tape.ShelfOrder
import com.pocketvcr.core.domain.tape.ShelfView
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
internal class ShelfModelUsageCountsTest : ShelfModelTestBase() {
  @Test
  fun shelf_whenTheIntrosLastCardWasSkipped_saysTheNoticeOnce_andMarksItShown() =
    test {
      usageCounts = FakeUsageCounts()
      val model = model()
      val events = eventsOf(model)
      runCurrent()

      assertEquals(listOf<ShelfModel.Event>(ShelfModel.Event.UsageCountsNotice), events)
      assertTrue(usageCounts.noticeShown.value)
    }

  @Test
  fun shelf_whenTheNoticeWasShown_saysNothing() =
    test {
      usageCounts = FakeUsageCounts(noticeShown = true)
      settings.update { AppSettings(usageCountsNoticeShown = true) }
      val model = model()
      val events = eventsOf(model)
      runCurrent()

      assertTrue(events.isEmpty())
    }

  @Test
  fun shelf_whereNothingIsCounted_saysNoNotice() =
    test {
      val model = model()
      val events = eventsOf(model)
      runCurrent()

      assertTrue(events.isEmpty())
      assertFalse(usageCounts.noticeShown.value)
    }

  @Test
  fun theShelfsOrderViewAndDoors_areCountedAsTokens() =
    test {
      val model = model()

      model.setOrder(ShelfOrder.DateShot)
      model.setView(ShelfView.Grid)
      model.storeOpened(StoreDoor.ShelfCount)
      runCurrent()

      assertEquals(
        listOf(
          AnalyticsEvent.ShelfChanged(order = "date_shot"),
          AnalyticsEvent.ShelfChanged(view = "grid"),
          AnalyticsEvent.StoreOpened(StoreDoor.ShelfCount),
        ),
        analytics.events,
      )
    }
}
