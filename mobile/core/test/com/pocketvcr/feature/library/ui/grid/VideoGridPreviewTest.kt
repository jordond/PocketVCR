package com.pocketvcr.feature.library.ui.grid

import com.pocketvcr.core.model.library.LibraryAccess
import com.pocketvcr.core.model.membership.Gate
import com.pocketvcr.core.model.membership.GuestLimits
import com.pocketvcr.core.model.membership.Standing
import com.pocketvcr.core.model.tape.sleeve.Sleeve
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.media.TapePlayerEvent
import com.pocketvcr.core.platform.video.PendingVideo
import com.pocketvcr.feature.library.ui.grid.VideoGridModel.Event
import com.pocketvcr.feature.library.ui.label.LabelMakerModel
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

internal class VideoGridPreviewTest : VideoGridTestBase() {
  @Test
  fun open_aVideoNotOnTheShelf_opensTheSheetAndTapesNothing() =
    test {
      val model = model()
      val events = eventsOf(model)

      model.open(id(2))
      runCurrent()

      val preview = assertNotNull(model.state.value.preview)
      assertEquals(listOf(fake.videos[2].video), preview.picks.map { it.ref })
      assertEquals(PreviewFrom.Tap, preview.from)
      assertEquals(model.state.value.nextSleeve, preview.sleeve)
      assertTrue(repository.current.isEmpty())
      assertTrue(events.isEmpty())
      assertFalse(model.state.value.adding)
    }

  @Test
  fun open_aVideoOnTheShelf_playsItsTapeWithNoSheet() =
    test {
      val tape = tapeOfVideos(2)
      val model = model()
      val events = eventsOf(model)

      model.open(id(2))
      runCurrent()

      assertNull(model.state.value.preview)
      assertEquals(listOf<Event>(Event.Play(tape.id)), events)
    }

  @Test
  fun open_loadsThePickAndPlaysIt() =
    test {
      val model = model()

      model.open(id(1))
      runCurrent()

      val player = players.single()
      assertEquals(listOf(fake.videos[1].video), player.clips.map { it.video })
      assertTrue(player.state.value.playing)
      assertEquals(
        16f / 9f,
        model.state.value.preview
          ?.shown
          ?.aspect,
      )
    }

  @Test
  fun confirm_onATape_addsAtOnceWithNoSheet() =
    test {
      val tape = tapeOfVideos(0)
      val model = model(addTo = tape.id)
      runCurrent()
      pick(model, 3)

      model.confirm()
      runCurrent()

      assertNull(model.state.value.preview)
      assertEquals(
        2,
        repository.current
          .single()
          .parts.size,
      )
    }

  @Test
  fun confirm_withoutATape_opensTheSheetOnThePicksInOrder() =
    test {
      val model = model()
      model.startSelecting()
      pick(model, 4, 1, 2)

      model.confirm()
      runCurrent()

      val preview = assertNotNull(model.state.value.preview)
      assertEquals(listOf(id(4), id(1), id(2)), preview.picks.map { it.id })
      assertEquals(PreviewFrom.Selection, preview.from)
      assertTrue(repository.current.isEmpty())
    }

  @Test
  fun closePreview_keepsTheSelection() =
    test {
      val model = model()
      model.startSelecting()
      pick(model, 1, 2)
      model.confirm()
      runCurrent()

      model.closePreview()
      runCurrent()

      val state = model.state.value
      assertNull(state.preview)
      assertTrue(state.selecting)
      assertEquals(listOf(id(1), id(2)), state.picked)
      assertTrue(players.single().closed)
    }

  @Test
  fun tapePreview_ofOne_makesTheTapeWithTheNameAndSleeve() =
    test {
      val model = model()
      model.open(id(0))
      runCurrent()
      model.setPreviewName("  Lake weekend ")
      model.setPreviewSleeve(Sleeve.Lime)

      model.tapePreview()
      runCurrent()

      val tape = repository.current.single()
      assertEquals("Lake weekend", tape.name)
      assertEquals(Sleeve.Lime, tape.sleeve)
      assertNull(model.state.value.preview)
    }

  @Test
  fun tapePreview_ofSeveral_makesTheTapeWithTheNameAndSleeve() =
    test {
      val model = model()
      model.startSelecting()
      pick(model, 1, 2, 3)
      model.confirm()
      runCurrent()
      model.setPreviewName("Summer")
      model.setPreviewSleeve(Sleeve.Orange)

      model.tapePreview()
      runCurrent()

      val tape = repository.current.single()
      assertEquals("Summer", tape.name)
      assertEquals(Sleeve.Orange, tape.sleeve)
      assertEquals(3, tape.parts.size)
    }

  @Test
  fun tapePreview_withNoName_leavesTheTapeDated() =
    test {
      val model = model()
      model.open(id(0))
      runCurrent()
      model.setPreviewName("   ")

      model.tapePreview()
      runCurrent()

      assertNull(repository.current.single().name)
    }

  @Test
  fun setPreviewName_keepsToTheLabelMakersLength() =
    test {
      val model = model()
      model.open(id(0))
      runCurrent()

      model.setPreviewName("x".repeat(LabelMakerModel.MaxNameLength + 5))

      assertEquals(
        LabelMakerModel.MaxNameLength,
        model.state.value.preview
          ?.name
          ?.length,
      )
    }

  @Test
  fun removePick_takesItOffTheSelectionToo() =
    test {
      val model = model()
      model.startSelecting()
      pick(model, 1, 2, 3)
      model.confirm()
      runCurrent()

      model.removePick(1)
      runCurrent()

      assertEquals(
        listOf(id(1), id(3)),
        model.state.value.preview
          ?.picks
          ?.map { it.id },
      )
      assertEquals(listOf(id(1), id(3)), model.state.value.picked)
    }

  @Test
  fun removePick_theLastOne_staysOn() =
    test {
      val model = model()
      model.open(id(0))
      runCurrent()

      model.removePick(0)

      assertEquals(
        1,
        model.state.value.preview
          ?.picks
          ?.size,
      )
    }

  @Test
  fun removePick_theOneShowing_showsTheNext() =
    test {
      val model = model()
      model.startSelecting()
      pick(model, 1, 2, 3)
      model.confirm()
      runCurrent()

      model.removePick(0)
      runCurrent()

      assertEquals(
        0,
        model.state.value.preview
          ?.showing,
      )
      assertEquals(
        fake.videos[2].video,
        players
          .single()
          .clips
          .last()
          .video,
      )
    }

  @Test
  fun ended_playsTheNextPickAndStopsAfterTheLast() =
    test {
      val model = model()
      model.startSelecting()
      pick(model, 1, 2)
      model.confirm()
      runCurrent()
      val player = players.single()

      player.emit(TapePlayerEvent.Ended(1.minutes))
      runCurrent()

      assertEquals(
        1,
        model.state.value.preview
          ?.showing,
      )
      assertEquals(fake.videos[2].video, player.clips.last().video)

      player.emit(TapePlayerEvent.Ended(1.minutes))
      runCurrent()

      assertEquals(
        1,
        model.state.value.preview
          ?.showing,
      )
      assertEquals(
        false,
        model.state.value.preview
          ?.playing,
      )
    }

  @Test
  fun showPick_loadsThatPickAtThePlace() =
    test {
      val model = model()
      model.startSelecting()
      pick(model, 1, 2)
      model.confirm()
      runCurrent()

      model.showPick(1, at = 20.minutes / 60)
      runCurrent()

      val clip = players.single().clips.last()
      assertEquals(fake.videos[2].video, clip.video)
      assertEquals(20.minutes / 60, clip.startAt)
      assertTrue(clip.startAt > Duration.ZERO)
    }

  @Test
  fun browsed_oneVideoThatIsATape_playsItWithNoSheet() =
    test {
      val tape = tapeOfVideos(2)
      val model = model()
      val events = eventsOf(model)

      model.browsed(listOf(fake.videos[2].video))
      runCurrent()

      assertNull(model.state.value.preview)
      assertEquals(listOf<Event>(Event.Play(tape.id)), events)
    }

  @Test
  fun browsed_aVideoTheGridDoesNotList_readsItsLengthAndDate() =
    test {
      val model = model()
      val brought = VideoRef.Uri("content://picked/0")

      model.browsed(listOf(brought))
      runCurrent()

      val pick = assertNotNull(model.state.value.preview).picks.single()
      assertNull(pick.id)
      assertEquals(1.minutes, pick.length)
      assertEquals(
        PreviewFrom.Browse,
        model.state.value.preview
          ?.from,
      )
    }

  @Test
  fun open_theFirstPickInICloud_playsTheFirstOnTheDevice() =
    test {
      downloads.pending[fake.videos[1].video] = PendingVideo(1.minutes)
      val model = model()
      model.startSelecting()
      pick(model, 1, 2)
      model.confirm()
      runCurrent()

      val preview = assertNotNull(model.state.value.preview)
      assertTrue(preview.picks[0].inCloud)
      assertEquals(1, preview.showing)
      assertTrue(preview.playing)
      assertEquals(listOf(fake.videos[2].video), players.single().clips.map { it.video })
    }

  @Test
  fun open_everyPickInICloud_loadsNothingAndDoesNotPlay() =
    test {
      downloads.pending[fake.videos[1].video] = PendingVideo(1.minutes)
      val model = model()

      model.open(id(1))
      runCurrent()

      assertEquals(
        false,
        model.state.value.preview
          ?.playing,
      )
      assertTrue(players.single().clips.isEmpty())
    }

  @Test
  fun ended_playsPastAPickInICloud() =
    test {
      downloads.pending[fake.videos[2].video] = PendingVideo(1.minutes)
      val model = model()
      model.startSelecting()
      pick(model, 1, 2, 3)
      model.confirm()
      runCurrent()

      players.single().emit(TapePlayerEvent.Ended(1.minutes))
      runCurrent()

      assertEquals(
        2,
        model.state.value.preview
          ?.showing,
      )
      assertEquals(
        fake.videos[3].video,
        players
          .single()
          .clips
          .last()
          .video,
      )
    }

  @Test
  fun pausePreview_pausesThePicture() =
    test {
      val model = model()
      model.open(id(0))
      runCurrent()

      model.pausePreview()

      assertEquals(
        false,
        model.state.value.preview
          ?.playing,
      )
      assertFalse(
        players
          .single()
          .state.value.playing,
      )
    }

  @Test
  fun closePreview_inAGridTheShelfOpenedThatCannotListTheLibrary_leavesTheGrid() =
    test {
      fake.access = LibraryAccess.PickerOnly
      val model = model()
      val events = eventsOf(model)
      model.browsed(List(2) { VideoRef.Uri("content://picked/$it") }, fromShelf = true)
      runCurrent()

      model.closePreview()
      runCurrent()

      assertEquals(listOf<Event>(Event.Leave), events)
    }

  @Test
  fun closePreview_thenOpenAgain_startsAFreshSheet() =
    test {
      val model = model()
      model.open(id(0))
      model.closePreview()
      model.open(id(1))
      runCurrent()

      val preview = assertNotNull(model.state.value.preview)
      assertEquals(listOf(id(1)), preview.picks.map { it.id })
      assertEquals(
        fake.videos[1].video,
        players
          .last()
          .clips
          .single()
          .video,
      )
    }

  @Test
  fun togglePreviewPlay_afterTheLastPickEnded_playsItAgainFromTheStart() =
    test {
      val model = model()
      model.open(id(0))
      runCurrent()
      val player = players.single()
      player.emit(TapePlayerEvent.Ended(1.minutes))
      runCurrent()

      model.togglePreviewPlay()
      runCurrent()

      assertEquals(Duration.ZERO, player.seeks.last())
      assertTrue(player.state.value.playing)
      assertEquals(
        true,
        model.state.value.preview
          ?.playing,
      )
    }
}

internal class VideoGridPreviewGateTest : VideoGridTestBase(standing = Standing()) {
  @Test
  fun open_aGuestsShelfIsFull_opensTheGateBeforeTheSheet() =
    test {
      shelfOf(GuestLimits.ShelfVideos)
      val model = model()
      val events = eventsOf(model)

      model.open(id(0))
      runCurrent()

      assertNull(model.state.value.preview)
      assertEquals(listOf<Event>(Event.OpenGate(Gate.Shelf)), events)
    }

  @Test
  fun browsed_aGuestsShelfIsFull_opensTheGateBeforeTheSheet() =
    test {
      shelfOf(GuestLimits.ShelfVideos)
      val model = model()
      val events = eventsOf(model)

      model.browsed(listOf(VideoRef.Uri("content://picked/0")))
      runCurrent()

      assertNull(model.state.value.preview)
      assertEquals(listOf<Event>(Event.OpenGate(Gate.Shelf)), events)
    }
}
