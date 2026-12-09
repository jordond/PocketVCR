package com.pocketvcr.feature.counter.ui

import com.pocketvcr.core.domain.tape.add.ShelveVideo
import com.pocketvcr.core.domain.tape.sleeve.FakeTapeLabels
import com.pocketvcr.core.model.tape.add.AddTapeOutcome
import com.pocketvcr.core.model.tape.add.NewLabel
import com.pocketvcr.core.model.tape.add.TapeReuse
import com.pocketvcr.core.model.tape.tape
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.feature.counter.ui.CounterModel.Event
import com.pocketvcr.testing.ModelTest
import com.pocketvcr.testing.collected
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private val Video = VideoRef.Uri("blob:video")

class CounterModelTest : ModelTest() {
  private var outcome: CompletableDeferred<AddTapeOutcome> = CompletableDeferred()
  private val shelved = mutableListOf<VideoRef>()
  private val shelve =
    object : ShelveVideo {
      override suspend fun invoke(
        video: VideoRef,
        reuse: TapeReuse,
        label: NewLabel?,
      ): AddTapeOutcome {
        shelved += video
        return outcome.await()
      }
    }

  @Test
  fun picked_aNewVideo_makesATapeAndHandsItOverWithItsPicture() =
    test {
      val made = tape(Video)
      val model = CounterModel(shelve, FakeTapeLabels())
      val events = collected(model.events)

      model.picked(listOf(Video))
      runCurrent()
      assertTrue(model.state.value.adding)

      outcome.complete(AddTapeOutcome.Added(made))
      runCurrent()

      assertEquals(listOf<Event>(Event.Made(made, picture = null)), events)
      assertFalse(model.state.value.adding)
    }

  @Test
  fun picked_theVideoThatIsAlreadyTheTape_playsIt() =
    test {
      val existing = tape(Video)
      val model = CounterModel(shelve, FakeTapeLabels())
      val events = collected(model.events)
      outcome.complete(AddTapeOutcome.Existing(existing))

      model.picked(listOf(Video))
      runCurrent()

      assertEquals(listOf<Event>(Event.Play(existing.id)), events)
    }

  @Test
  fun picked_anUnreadableVideo_saysSo() =
    test {
      val model = CounterModel(shelve, FakeTapeLabels())
      val events = collected(model.events)
      outcome.complete(AddTapeOutcome.Unreadable)

      model.picked(listOf(Video))
      runCurrent()

      assertEquals(listOf<Event>(Event.Unreadable), events)
    }

  @Test
  fun picked_whileAVideoIsBeingMade_isIgnored() =
    test {
      val model = CounterModel(shelve, FakeTapeLabels())

      model.picked(listOf(Video))
      runCurrent()
      model.picked(listOf(VideoRef.Uri("blob:other")))
      runCurrent()

      assertEquals(listOf<VideoRef>(Video), shelved)
    }
}
