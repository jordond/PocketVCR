package com.pocketvcr.feature.counter.ui

import com.pocketvcr.core.domain.tape.AddTapeOutcome
import com.pocketvcr.core.domain.tape.ShelveVideo
import com.pocketvcr.core.domain.tape.TapeReuse
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.domain.tape.tape
import com.pocketvcr.core.platform.media.FakeTapeLabels
import com.pocketvcr.feature.counter.ui.CounterModel.Event
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private val Video = VideoRef.Uri("blob:video")

class CounterModelTest {
  private val dispatcher = StandardTestDispatcher()
  private var outcome: CompletableDeferred<AddTapeOutcome> = CompletableDeferred()
  private val shelved = mutableListOf<VideoRef>()
  private val shelve =
    object : ShelveVideo {
      override suspend fun invoke(
        video: VideoRef,
        reuse: TapeReuse,
      ): AddTapeOutcome {
        shelved += video
        return outcome.await()
      }
    }

  @BeforeTest
  fun setUp() = Dispatchers.setMain(dispatcher)

  @AfterTest
  fun tearDown() = Dispatchers.resetMain()

  private fun test(body: suspend TestScope.() -> Unit) = runTest(dispatcher) { body() }

  private fun TestScope.eventsOf(model: CounterModel): List<Event> {
    val events = mutableListOf<Event>()
    backgroundScope.launch { model.events.collect { events += it } }
    return events
  }

  @Test
  fun picked_aNewVideo_makesATapeAndHandsItOverWithItsPicture() =
    test {
      val made = tape(Video)
      val model = CounterModel(shelve, FakeTapeLabels())
      val events = eventsOf(model)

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
      val events = eventsOf(model)
      outcome.complete(AddTapeOutcome.Existing(existing))

      model.picked(listOf(Video))
      runCurrent()

      assertEquals(listOf<Event>(Event.Play(existing.id)), events)
    }

  @Test
  fun picked_anUnreadableVideo_saysSo() =
    test {
      val model = CounterModel(shelve, FakeTapeLabels())
      val events = eventsOf(model)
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
