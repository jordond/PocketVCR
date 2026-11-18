package com.pocketvcr.feature.library.ui.grid

import com.pocketvcr.core.domain.membership.Gate
import com.pocketvcr.core.domain.membership.Standing
import com.pocketvcr.core.domain.tape.AddTapeOutcome
import com.pocketvcr.core.domain.tape.FakeAddTape
import com.pocketvcr.core.domain.tape.PrepareProgress
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.TapeLimits
import com.pocketvcr.core.domain.tape.TapeReuse
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.platform.media.MediaError
import com.pocketvcr.feature.library.ui.grid.VideoGridModel.Event
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

internal class VideoGridBrowsedTest : VideoGridTestBase() {
  @Test
  fun browsed_oneVideoForANewTape_isMadeAsFromACell() =
    test {
      val model = model()
      val events = eventsOf(model)

      model.browsed(listOf(VideoRef.Uri("content://picked/1")))
      runCurrent()

      assertEquals(listOf<VideoRef>(VideoRef.Uri("content://picked/1")), addTape.added)
      assertIs<Event.Taped>(events.single())
    }

  @Test
  fun browsed_severalThatFit_goStraightToTheTaping() =
    test {
      val model = model()
      val events = eventsOf(model)
      val picked = List(3) { VideoRef.Uri("content://picked/$it") }

      model.browsed(picked)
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
  fun browsed_moreThanFit_putsOnTheOnesThatFitAfterTheDialogNamesTheRest() =
    test {
      val model = model()
      val events = eventsOf(model)
      val picked = List(TapeLimits.MostVideos + 2) { VideoRef.Uri("content://picked/$it") }

      model.browsed(picked)
      runCurrent()

      val over = model.state.value.overLimit
      assertEquals(PickBound.Tape, over?.bound)
      assertEquals(TapeLimits.MostVideos, over?.limit)
      assertEquals(TapeLimits.MostVideos, over?.fit)
      assertEquals(picked.takeLast(2), over?.leftOff)
      assertTrue(repository.current.isEmpty())

      model.dismissOverLimit()
      runCurrent()

      assertNull(model.state.value.overLimit)
      assertEquals(
        picked.take(TapeLimits.MostVideos),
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

      assertTrue(model.browsed(brought))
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

      assertTrue(model.browsed(listOf(brought)))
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

      assertTrue(!model.browsed(listOf(fake.videos[3].video)))
      runCurrent()

      assertNull(model.state.value.taping)
      assertEquals(listOf(id(2), id(3)), model.state.value.picked)
      assertTrue(repository.current.isEmpty())
    }

  @Test
  fun browsed_whileVideosArePickedAndNotAllFit_namesTheBrowsedOnesThatDoNot() =
    test {
      val model = model()
      model.startSelecting()
      pick(model, *IntArray(TapeLimits.MostVideos - 1) { it })
      val brought = List(3) { VideoRef.Uri("content://picked/$it") }

      assertTrue(model.browsed(brought))
      runCurrent()

      val over = model.state.value.overLimit
      assertEquals(TapeLimits.MostVideos, over?.fit)
      assertEquals(brought.drop(1), over?.leftOff)
      model.dismissOverLimit()
      runCurrent()
      val made = repository.current.single()
      assertEquals(TapeLimits.MostVideos, made.parts.size)
      assertEquals(brought.first(), made.parts.last().video)
    }

  @Test
  fun browsed_forAGuestMoreThanTheShelfHolds_namesTheShelfsLimit() =
    test {
      membership.standing.value = Standing()
      shelfOf(4)
      val model = model()
      val picked = List(5) { VideoRef.Uri("content://picked/$it") }

      model.browsed(picked)
      runCurrent()

      val over = model.state.value.overLimit
      assertEquals(PickBound.Shelf, over?.bound)
      assertEquals(6, over?.limit)
      assertEquals(2, over?.fit)
      assertEquals(3, over?.leftOff?.size)
    }

  @Test
  fun browsed_aGuestWhoseShelfIsFull_opensTheGate() =
    test {
      membership.standing.value = Standing()
      shelfOf(6)
      val model = model()
      val events = eventsOf(model)

      model.browsed(List(2) { VideoRef.Uri("content://picked/$it") })
      runCurrent()

      assertEquals(listOf<Event>(Event.OpenGate(Gate.Shelf)), events)
      assertNull(model.state.value.overLimit)
    }

  @Test
  fun browsed_ontoAFullTape_namesEveryVideoAndAddsNone() =
    test {
      val tape = tapeOfVideos(*IntArray(TapeLimits.MostVideos) { it })
      val model = model()
      model.addTo(tape.id)
      runCurrent()

      model.browsed(List(2) { VideoRef.Uri("content://picked/$it") })
      runCurrent()

      assertEquals(
        0,
        model.state.value.overLimit
          ?.fit,
      )
      assertEquals(
        2,
        model.state.value.overLimit
          ?.leftOff
          ?.size,
      )
      model.dismissOverLimit()
      runCurrent()
      assertEquals(emptyList(), prepare.added)
    }

  @Test
  fun browsed_videosTheTapeHoldsAndDuplicates_areNotCountedAgainstTheRoom() =
    test {
      val tape = tapeOfVideos(*IntArray(TapeLimits.MostVideos - 1) { it })
      val model = model()
      model.addTo(tape.id)
      runCurrent()
      val held = fake.videos[0].video
      val fresh = VideoRef.Uri("content://picked/1")

      model.browsed(listOf(held, fresh, fresh))
      runCurrent()

      assertNull(model.state.value.overLimit)
      assertEquals(
        TapeLimits.MostVideos,
        repository.current
          .single()
          .parts.size,
      )
    }

  @Test
  fun browse_whileVideosArePicked_asksForTheRoomBesideThem() =
    test {
      val model = model()
      model.startSelecting()
      pick(model, 1, 2)

      assertEquals(TapeLimits.MostVideos - 2, model.browse())
    }

  @Test
  fun browse_aGuestWhoseShelfIsFull_opensTheGateAndNoPicker() =
    test {
      membership.standing.value = Standing()
      shelfOf(6)
      val model = model()
      val events = eventsOf(model)

      assertNull(model.browse())
      runCurrent()

      assertEquals(listOf<Event>(Event.OpenGate(Gate.Shelf)), events)
    }

  @Test
  fun browse_ontoAFullTape_opensNoPicker() =
    test {
      val tape = tapeOfVideos(*IntArray(TapeLimits.MostVideos) { it })
      val model = model()
      val events = eventsOf(model)
      model.addTo(tape.id)
      runCurrent()

      assertNull(model.browse())
      runCurrent()

      assertTrue(events.isEmpty())
    }
}
