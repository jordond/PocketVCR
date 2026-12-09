package com.pocketvcr.feature.library.ui.grid

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.model.membership.Gate
import com.pocketvcr.core.model.membership.GuestLimits
import com.pocketvcr.core.model.membership.Standing
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.media.ProbeOutcome
import com.pocketvcr.core.platform.media.TapePlayerEvent
import com.pocketvcr.core.platform.video.PendingVideo
import com.pocketvcr.feature.library.ui.grid.VideoGridModel.Event
import com.pocketvcr.testing.playable
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

internal class VideoGridPreviewPlayTest : VideoGridTestBase() {
  private fun video(index: Int): VideoRef = fake.videos[index].video

  @Test
  fun open_aPortraitVideo_takesItsShape() =
    test {
      prober.outcomes[video(0)] = playable(1.minutes, size = IntSize(1080, 1920))
      val model = model()

      model.open(id(0))
      runCurrent()

      assertEquals(
        1080f / 1920f,
        model.state.value.preview
          ?.shown
          ?.aspect,
      )
    }

  @Test
  fun open_aProbeWithNoSize_leavesTheShapeUnknown() =
    test {
      prober.outcomes[video(0)] = playable(1.minutes, size = IntSize(0, 1080))
      val model = model()

      model.open(id(0))
      runCurrent()

      assertNull(
        model.state.value.preview
          ?.shown
          ?.aspect,
      )
    }

  @Test
  fun open_aVideoThatCannotBeProbed_leavesTheShapeUnknownAndStillPlays() =
    test {
      prober.outcome = ProbeOutcome.Unplayable(com.pocketvcr.core.model.media.MediaError.Unreadable)
      val model = model()

      model.open(id(0))
      runCurrent()

      assertNull(
        model.state.value.preview
          ?.shown
          ?.aspect,
      )
      assertEquals(listOf(video(0)), players.single().clips.map { it.video })
    }

  @Test
  fun open_aPickInICloud_isNotProbed() =
    test {
      downloads.pending[video(1)] = PendingVideo(1.minutes)
      val model = model()
      model.startSelecting()
      pick(model, 1, 2)

      model.confirm()
      runCurrent()

      assertFalse(video(1) in prober.probed)
      assertTrue(video(2) in prober.probed)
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

  @Test
  fun togglePreviewPlay_afterSeveralEnded_startsAgainAtTheFirst() =
    test {
      val model = model()
      model.startSelecting()
      pick(model, 1, 2)
      model.confirm()
      runCurrent()
      val player = players.single()
      player.emit(TapePlayerEvent.Ended(1.minutes))
      runCurrent()
      player.emit(TapePlayerEvent.Ended(1.minutes))
      runCurrent()

      model.togglePreviewPlay()
      runCurrent()

      assertEquals(
        0,
        model.state.value.preview
          ?.showing,
      )
      assertEquals(video(1), player.clips.last().video)
    }

  @Test
  fun togglePreviewPlay_afterTheEndWasScrubbedBack_playsOnFromThere() =
    test {
      val model = model()
      model.open(id(0))
      runCurrent()
      val player = players.single()
      player.emit(TapePlayerEvent.Ended(1.minutes))
      runCurrent()
      model.seekPreview(20.seconds)

      model.togglePreviewPlay()
      runCurrent()

      assertEquals(20.seconds, player.seeks.last())
      assertTrue(player.state.value.playing)
      assertEquals(1, player.clips.size)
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
