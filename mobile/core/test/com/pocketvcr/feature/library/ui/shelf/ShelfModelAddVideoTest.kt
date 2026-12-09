package com.pocketvcr.feature.library.ui.shelf

import com.pocketvcr.core.data.tape.addVideo
import com.pocketvcr.core.domain.tape.add.ShelveVideo
import com.pocketvcr.core.model.library.LibraryAccess
import com.pocketvcr.core.model.membership.GuestLimits
import com.pocketvcr.core.model.membership.Standing
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.TapeLimits
import com.pocketvcr.core.model.tape.add.AddTapeOutcome
import com.pocketvcr.core.model.tape.add.NewLabel
import com.pocketvcr.core.model.tape.add.TapeReuse
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.media.BlankImageBitmap
import com.pocketvcr.feature.library.ui.shelf.ShelfModel.Event
import com.pocketvcr.testing.collected
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class ShelfModelAddVideoTest : ShelfModelTestBase() {
  @Test
  fun addVideo_accessFull_opensTheGrid() =
    test {
      library.access = LibraryAccess.Full
      val model = model()
      val events = collected(model.events)

      model.addVideo()
      runCurrent()

      assertEquals(listOf<Event>(Event.OpenGrid), events)
    }

  @Test
  fun addVideo_accessLimited_opensTheGrid() =
    test {
      library.access = LibraryAccess.Limited
      val model = model()
      val events = collected(model.events)

      model.addVideo()
      runCurrent()

      assertEquals(listOf<Event>(Event.OpenGrid), events)
    }

  @Test
  fun addVideo_requestPending_isIgnored() =
    test {
      val model = model()
      val asked = mutableListOf<Event>()
      backgroundScope.launch {
        model.events.collect { pending ->
          pending.forEach { event ->
            if (event == Event.AskAccess) asked += event
            model.handle(event)
          }
        }
      }

      model.beginAddVideo()
      runCurrent()
      model.beginAddVideo()
      runCurrent()
      assertEquals(1, asked.size)

      model.addVideo()
      model.beginAddVideo()
      runCurrent()
      assertEquals(2, asked.size)
    }

  @Test
  fun addVideo_pickerOnly_opensThePicker() =
    test {
      library.access = LibraryAccess.PickerOnly
      val model = model()
      val events = collected(model.events)

      model.addVideo()
      runCurrent()

      assertEquals(listOf<Event>(Event.OpenPicker(TapeLimits.MostVideos)), events)
    }

  @Test
  fun add_aNewTape_isReadyForTheTapingOnceItsPictureIs() =
    test {
      val picture = BlankImageBitmap()
      labels.picture = picture
      val model = model()

      model.add(video)
      runCurrent()

      val tape =
        model.state.value.tapes
          .single()
      assertEquals(ShelfModel.Incoming(tape.id, ready = true), model.state.value.incoming)
      assertEquals(mapOf(tape.id to picture), model.state.value.pictures)
      assertEquals(listOf(tape.id), labels.made)
    }

  @Test
  fun shelved_onceTheTapingHasBegun_showsTheSleeveAgain() =
    test {
      val model = model()
      model.add(video)
      runCurrent()

      model.shelved()

      assertNull(model.state.value.incoming)
    }

  @Test
  fun shelve_aTapeMadeFromTheGrid_holdsItUntilTheShelfHasIt() =
    test {
      val model = model()
      val id = TapeId("not-yet")

      model.shelve(id)
      runCurrent()
      assertEquals(ShelfModel.Incoming(id), model.state.value.incoming)

      val tape = repository.addVideo(video, length)
      model.shelve(tape.id)
      runCurrent()

      assertEquals(ShelfModel.Incoming(tape.id, ready = true), model.state.value.incoming)
    }

  @Test
  fun add_aVideoThatCannotBeMadeIntoATape_saysItCannotBeReadAndHoldsNothing() =
    test {
      val failing =
        object : ShelveVideo {
          override suspend fun invoke(
            video: VideoRef,
            reuse: TapeReuse,
            label: NewLabel?,
          ): AddTapeOutcome = error("disk full")
        }
      val model = model(shelveVideo = failing)
      val events = collected(model.events)

      model.add(video)
      runCurrent()

      assertEquals(listOf<Event>(Event.Unreadable), events)
      assertNull(model.state.value.incoming)
      assertTrue(repository.current.isEmpty())
    }

  @Test
  fun add_aVideoThatIsAlreadyATape_holdsNothingAndPlaysIt() =
    test {
      val tape = repository.addVideo(video, length)
      val model = model()
      val events = collected(model.events)

      model.add(video)
      runCurrent()

      assertNull(model.state.value.incoming)
      assertEquals(listOf<Event>(Event.Play(tape.id)), events)
    }

  @Test
  fun addVideo_accessNone_opensThePicker() =
    test {
      library.access = LibraryAccess.None
      val model = model()
      val events = collected(model.events)

      model.addVideo()
      runCurrent()

      assertEquals(listOf<Event>(Event.OpenPicker(TapeLimits.MostVideos)), events)
    }

  @Test
  fun addVideo_accessRefusedForAGuest_holdsThePickerToTheShelfsRoom() =
    test {
      membership.standing.value = Standing()
      repeat(4) { repository.addVideo(VideoRef.File("held-$it.mp4"), length) }
      val model = model()
      val events = collected(model.events)

      model.addVideo()
      runCurrent()

      assertEquals(listOf<Event>(Event.OpenPicker(GuestLimits.ShelfVideos - 4)), events)
    }

  @Test
  fun picked_severalVideos_sendsThemAllToTheGridInTheOrderPicked() =
    test {
      val model = model()
      val events = collected(model.events)
      val videos = List(3) { VideoRef.File("picked-$it.mp4") }

      model.picked(videos)
      runCurrent()

      assertEquals(listOf<Event>(Event.TapeSeveral(videos)), events)
      assertTrue(repository.current.isEmpty())
    }

  @Test
  fun picked_oneVideo_isPutOnTheShelfAsATapeOfOne() =
    test {
      val model = model()
      val events = collected(model.events)

      model.picked(listOf(video))
      runCurrent()

      assertEquals(
        listOf(video),
        repository.current
          .single()
          .parts
          .map { it.video },
      )
      assertTrue(events.none { it is Event.TapeSeveral })
    }
}
