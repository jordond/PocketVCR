package com.pocketvcr.feature.library.ui.grid

import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.feature.library.ui.grid.VideoGridModel.Event
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class VideoGridBrowsedTest : VideoGridTestBase() {
  @Test
  fun browsed_oneVideoForANewTape_isMadeAsFromACell() =
    test {
      val model = model()
      val events = eventsOf(model)

      browseAndTape(model, listOf(VideoRef.Uri("content://picked/1")))
      runCurrent()

      assertEquals(listOf<VideoRef>(VideoRef.Uri("content://picked/1")), addTape.added)
      assertIs<Event.Taped>(events.single())
    }

  @Test
  fun browsed_several_goStraightToTheTaping() =
    test {
      val model = model()
      val events = eventsOf(model)
      val picked = List(3) { VideoRef.Uri("content://picked/$it") }

      browseAndTape(model, picked)
      runCurrent()

      assertEquals(
        picked,
        repository.current
          .single()
          .parts
          .map { it.video },
      )
      assertTrue(model.state.value.taping != null)
    }

  @Test
  fun browsed_whileVideosArePicked_putsThemAfterThePicksOnOneTape() =
    test {
      val model = model()
      model.startSelecting()
      pick(model, 4, 1)
      val brought = List(2) { VideoRef.Uri("content://picked/$it") }

      browseAndTape(model, brought)
      runCurrent()

      assertEquals(
        listOf(fake.videos[4].video, fake.videos[1].video) + brought,
        repository.current
          .single()
          .parts
          .map { it.video },
      )
      assertEquals(
        4,
        model.state.value.taping
          ?.of,
      )
    }

  @Test
  fun browsed_oneVideoWhileOneIsPicked_putsBothOnOneTape() =
    test {
      val model = model()
      model.startSelecting()
      pick(model, 2)
      val brought = VideoRef.Uri("content://picked/1")

      browseAndTape(model, listOf(brought))
      runCurrent()

      assertEquals(
        listOf(fake.videos[2].video, brought),
        repository.current
          .single()
          .parts
          .map { it.video },
      )
    }

  @Test
  fun browsed_aVideoThatIsPickedAlready_startsNothingAndKeepsThePicks() =
    test {
      val model = model()
      model.startSelecting()
      pick(model, 2, 3)

      browseAndTape(model, listOf(fake.videos[3].video))
      runCurrent()

      assertNull(model.state.value.taping)
      assertEquals(listOf(id(2), id(3)), model.state.value.picked)
      assertTrue(repository.current.isEmpty())
    }

  @Test
  fun browse_whileVideosArePicked_opensThePicker() =
    test {
      val model = model()
      model.startSelecting()
      pick(model, 1, 2)
      val events = eventsOf(model)

      model.browse()
      runCurrent()

      assertEquals(listOf<Event>(Event.OpenPicker), events)
    }
}
