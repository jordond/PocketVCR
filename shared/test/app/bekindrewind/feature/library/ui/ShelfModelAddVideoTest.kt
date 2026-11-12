package app.bekindrewind.feature.library.ui

import app.bekindrewind.core.domain.library.LibraryAccess
import app.bekindrewind.feature.library.ui.ShelfModel.Event
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
internal class ShelfModelAddVideoTest : ShelfModelTestBase() {
  @Test
  fun addVideo_accessFull_opensTheGrid() =
    test {
      library.access = LibraryAccess.Full
      val model = model()
      val events = eventsOf(model)

      model.addVideo()
      runCurrent()

      assertEquals(listOf<Event>(Event.OpenGrid), events)
    }

  @Test
  fun addVideo_accessLimited_opensTheGrid() =
    test {
      library.access = LibraryAccess.Limited
      val model = model()
      val events = eventsOf(model)

      model.addVideo()
      runCurrent()

      assertEquals(listOf<Event>(Event.OpenGrid), events)
    }

  @Test
  fun addVideo_requestPending_isIgnored() =
    test {
      val model = model()

      assertTrue(model.beginAddVideo())
      assertFalse(model.beginAddVideo())

      model.addVideo()
      assertTrue(model.beginAddVideo())
    }

  @Test
  fun addVideo_pickerOnly_opensThePicker() =
    test {
      library.access = LibraryAccess.PickerOnly
      val model = model()
      val events = eventsOf(model)

      model.addVideo()
      runCurrent()

      assertEquals(listOf<Event>(Event.OpenPicker), events)
    }

  @Test
  fun addVideo_accessNone_opensThePicker() =
    test {
      library.access = LibraryAccess.None
      val model = model()
      val events = eventsOf(model)

      model.addVideo()
      runCurrent()

      assertEquals(listOf<Event>(Event.OpenPicker), events)
    }
}
