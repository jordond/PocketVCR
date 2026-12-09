package com.pocketvcr.feature.library.ui.shelf

import com.pocketvcr.core.data.analytics.FakeUsageCounts
import com.pocketvcr.core.model.analytics.AnalyticsEvent
import com.pocketvcr.core.model.analytics.StoreDoor
import com.pocketvcr.core.model.settings.AppSettings
import com.pocketvcr.core.model.tape.shelf.ShelfOrder
import com.pocketvcr.core.model.tape.shelf.ShelfView
import com.pocketvcr.testing.collected
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class ShelfModelUsageCountsTest : ShelfModelTestBase() {
  @Test
  fun shelf_introsLastCardWasSkipped_saysTheNoticeOnceAndMarksItShown() =
    test {
      usageCounts = FakeUsageCounts()
      val model = model()
      val events = collected(model.events)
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
      val events = collected(model.events)
      runCurrent()

      assertTrue(events.isEmpty())
    }

  @Test
  fun shelf_whereNothingIsCounted_saysNoNotice() =
    test {
      val model = model()
      val events = collected(model.events)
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
      // The order and the view are counted once they are kept, which is after the call returns.
      runCurrent()
      model.storeOpened(StoreDoor.FootButton)
      runCurrent()

      assertEquals(
        listOf(
          AnalyticsEvent.ShelfChanged(order = "date_shot"),
          AnalyticsEvent.ShelfChanged(view = "grid"),
          AnalyticsEvent.StoreOpened(StoreDoor.FootButton),
        ),
        analytics.events,
      )
    }
}
