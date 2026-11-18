package com.pocketvcr.feature.library.ui.grid

import androidx.lifecycle.viewModelScope
import com.pocketvcr.core.domain.membership.Gate
import com.pocketvcr.core.domain.membership.Standing
import com.pocketvcr.core.domain.tape.AddTapeOutcome
import com.pocketvcr.core.domain.tape.FakeAddTape
import com.pocketvcr.core.domain.tape.PrepareProgress
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.TapeLimits
import com.pocketvcr.core.domain.tape.TapeReuse
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.domain.tape.addVideo
import com.pocketvcr.core.platform.media.MediaError
import com.pocketvcr.feature.library.ui.grid.VideoGridModel.Event
import com.pocketvcr.ui.components.taping.TapingCount
import com.pocketvcr.ui.components.taping.TapingStep
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

internal class VideoGridConfirmTest : VideoGridTestBase() {
  @Test
  fun confirm_oneVideoForANewTape_isMadeAsFromACell() =
    test {
      val model = model()
      val events = eventsOf(model)
      model.startSelecting()
      pick(model, 2)

      assertTrue(model.confirm())
      runCurrent()

      assertEquals(listOf(fake.videos[2].video), addTape.added)
      assertTrue(prepare.added.isEmpty())
      assertIs<Event.Taped>(events.single())
    }

  @Test
  fun open_aVideoThatIsOnTheShelf_playsItsTape() =
    test {
      val shelf = repository.addVideo(fake.videos[3].video, 1.minutes)
      val model = model()
      val events = eventsOf(model)

      assertTrue(!model.open(id(3)))
      runCurrent()

      assertEquals(listOf<Event>(Event.Play(shelf.id)), events)
    }

  @Test
  fun confirm_oneVideoThatIsOnTheShelf_makesAnotherTape() =
    test {
      val shelf = repository.addVideo(fake.videos[3].video, 1.minutes)
      val model = model()
      val events = eventsOf(model)
      model.startSelecting()
      pick(model, 3)

      assertTrue(model.confirm())
      runCurrent()

      assertEquals(2, repository.current.size)
      val made = repository.current.single { it.id != shelf.id }
      assertEquals(listOf<Event>(Event.Taped(made.id)), events)
    }

  @Test
  fun confirm_severalWithTheFirstOnTheShelf_makeANewTapeAndLeaveTheOldOne() =
    test {
      val shelf = repository.addVideo(fake.videos[4].video, 1.minutes)
      val model = model()
      model.startSelecting()
      pick(model, 4, 1, 7)

      assertTrue(model.confirm())
      runCurrent()

      assertEquals(2, repository.current.size)
      assertEquals(
        listOf(fake.videos[4].video),
        repository.current
          .single { it.id == shelf.id }
          .parts
          .map { it.video },
      )
      val made = repository.current.single { it.id != shelf.id }
      assertEquals(listOf(4, 1, 7).map { fake.videos[it].video }, made.parts.map { it.video })
    }

  @Test
  fun confirm_several_makeOneTapeInTheOrderPickedAndTapesWhenAllAreReady() =
    test {
      val model = model()
      val events = eventsOf(model)
      model.startSelecting()
      pick(model, 4, 1, 7)
      val held = CompletableDeferred<Unit>()
      prepare.hold = held

      assertTrue(model.confirm())
      runCurrent()

      // Until the add is stored nothing is ready: the card starts at the first video with an empty bar.
      assertEquals(TapingCount(1, 3, 0, 3, 0f, TapingStep.Waiting, 0), model.state.value.taping)
      held.complete(Unit)
      runCurrent()

      assertEquals(listOf<TapeId?>(null), prepare.added)
      val tape = repository.current.single()
      assertEquals(listOf(4, 1, 7).map { fake.videos[it].video }, tape.parts.map { it.video })
      assertEquals(
        3,
        model.state.value.taping
          ?.of,
      )

      prepare.finish()
      runCurrent()

      assertNull(model.state.value.taping)
      assertEquals(listOf<Event>(Event.Taped(tape.id)), events)
    }

  @Test
  fun confirm_addingToATapeBeforeTheAddIsStored_countsOnlyWhatTheTapeHeld() =
    test {
      val tape = tapeOfVideos(0, 1)
      val model = model()
      model.addTo(tape.id)
      runCurrent()
      pick(model, 4, 5, 6)
      prepare.hold = CompletableDeferred()

      model.confirm()
      runCurrent()

      val count = model.state.value.taping
      assertEquals(1, count?.position)
      assertEquals(3, count?.of)
      assertEquals(2, count?.onTape)
      assertEquals(5, count?.tapeTotal)
      assertEquals(0f, count?.fraction)
    }

  @Test
  fun taping_countsAcrossAllTheVideosFromThePrepareQueue() =
    test {
      val model = model()
      model.startSelecting()
      pick(model, 1, 2, 3, 4, 5)
      model.confirm()
      runCurrent()
      val queued = prepare.current.value

      prepare.progress(queued[0].part, PrepareProgress.Ready)
      prepare.progress(queued[1].part, PrepareProgress.Ready)
      prepare.progress(queued[2].part, PrepareProgress.Copying(0.5f))
      runCurrent()

      val count = model.state.value.taping
      assertEquals(3, count?.position)
      assertEquals(5, count?.of)
      assertEquals(2, count?.onTape)
      assertEquals(0.5f, count?.fraction)
    }

  @Test
  fun confirm_addingToATape_addsAfterThoseThereAndLeavesTheGridWithoutPlayingIt() =
    test {
      val tape = tapeOfVideos(0, 3)
      val model = model()
      val events = eventsOf(model)
      model.addTo(tape.id)
      runCurrent()
      pick(model, 5, 4)

      assertTrue(model.confirm())
      runCurrent()

      assertEquals(listOf<TapeId?>(tape.id), prepare.added)
      assertEquals(
        listOf(0, 3, 5, 4).map { fake.videos[it].video },
        repository.current
          .single()
          .parts
          .map { it.video },
      )
      prepare.finish()
      runCurrent()
      assertEquals(listOf<Event>(Event.Leave), events)
    }

  @Test
  fun cancelTaping_cancelsTheBatchAndTheTapeIsLeftAsItWas() =
    test {
      val model = model()
      val events = eventsOf(model)
      model.startSelecting()
      pick(model, 1, 2)
      model.confirm()
      runCurrent()

      model.cancelTaping()
      runCurrent()

      assertEquals(listOf(prepare.batch), prepare.cancelled)
      assertEquals(listOf<Event>(Event.Cancelled), events)
      assertNull(model.state.value.taping)
    }

  @Test
  fun keepBrowsing_dropsTheCardAndLeavesTheWorkRunning() =
    test {
      val model = model()
      val events = eventsOf(model)
      model.startSelecting()
      pick(model, 1, 2)
      model.confirm()
      runCurrent()

      model.keepBrowsing()
      prepare.finish()
      runCurrent()

      assertNull(model.state.value.taping)
      assertEquals(emptyList(), prepare.cancelled)
      assertEquals(emptyList(), events)
      assertEquals(emptyList(), model.state.value.picked)
    }

  @Test
  fun taping_everyVideoFailed_saysSoAndShelvesNothing() =
    test {
      val model = model()
      val events = eventsOf(model)
      model.startSelecting()
      pick(model, 1, 2)
      model.confirm()
      runCurrent()
      val parts = prepare.current.value.map { it.part }

      prepare.finish(ready = emptyList(), failed = parts)
      runCurrent()

      assertEquals(listOf<Event>(Event.AllFailed), events)
      assertNull(model.state.value.taping)
    }

  @Test
  fun taping_oneVideoFailed_theOthersAreShelvedAndTheCardCountsTheFailure() =
    test {
      val model = model()
      val events = eventsOf(model)
      model.startSelecting()
      pick(model, 1, 2, 3)
      model.confirm()
      runCurrent()
      val tape = repository.current.single()
      val parts = prepare.current.value.map { it.part }
      prepare.progress(parts[0], PrepareProgress.Failed(com.pocketvcr.core.platform.media.MediaError.Unreadable))
      runCurrent()
      assertEquals(
        1,
        model.state.value.taping
          ?.leftOff,
      )

      prepare.finish(ready = parts.drop(1), failed = parts.take(1))
      runCurrent()

      assertEquals(listOf<Event>(Event.Taped(tape.id)), events)
    }

  @Test
  fun taping_nothingNeededMakingReady_tapesAtOnce() =
    test {
      prepare.queues = false
      val model = model()
      val events = eventsOf(model)
      model.startSelecting()
      pick(model, 1, 2)

      model.confirm()
      runCurrent()

      assertEquals(listOf<Event>(Event.Taped(repository.current.single().id)), events)
    }

  @Test
  fun confirm_theGuestsShelfHasNoRoomForTheFirst_opensTheGate() =
    test {
      val model = model(FakeAddTape { AddTapeOutcome.ShelfFull })
      val events = eventsOf(model)
      model.startSelecting()
      pick(model, 1, 2)

      model.confirm()
      runCurrent()

      assertEquals(listOf<Event>(Event.OpenGate(Gate.Shelf)), events)
      assertNull(model.state.value.taping)
    }

  @Test
  fun confirm_noVideoCouldBeRead_saysNoneCanBePlayed() =
    test {
      val model = model(FakeAddTape { AddTapeOutcome.Unreadable })
      val events = eventsOf(model)
      model.startSelecting()
      pick(model, 1, 2)

      model.confirm()
      runCurrent()

      assertEquals(listOf<Event>(Event.AllFailed), events)
    }

  @Test
  fun confirm_theTapeFilledMeanwhile_namesWhatWasLeftAtOnceAndShelvesAfterTheDialog() =
    test {
      val tape = tapeOfVideos(0, 3)
      val model = model()
      val events = eventsOf(model)
      model.addTo(tape.id)
      runCurrent()
      pick(model, 5, 6)
      // The tape fills from somewhere else after the picks were checked.
      addParts(tape, List(TapeLimits.MostVideos - 3) { VideoRef.Uri("content://other/$it") })

      model.confirm()
      runCurrent()

      assertNull(model.state.value.taping)
      assertEquals(
        listOf(fake.videos[6].video),
        model.state.value.overLimit
          ?.leftOff,
      )
      assertEquals(emptyList(), events)

      model.dismissOverLimit()
      runCurrent()

      assertEquals(listOf<Event>(Event.Leave), events)
    }

  @Test
  fun taping_aSecondVideoOntoATapeOfOne_countsOnlyTheNewVideo() =
    test {
      val tape = tapeOfVideos(0)
      val model = model()
      model.addTo(tape.id)
      runCurrent()
      pick(model, 5)

      model.confirm()
      runCurrent()
      // The queue also makes the tape's own video ready, which is not part of this add.
      val queued = prepare.current.value
      assertEquals(2, queued.size)
      prepare.progress(queued[0].part, PrepareProgress.Ready)
      prepare.progress(queued[1].part, PrepareProgress.Copying(0.5f))
      runCurrent()

      val count = model.state.value.taping
      assertEquals(1, count?.position)
      assertEquals(1, count?.of)
      assertEquals(0.75f, count?.fraction)
      assertEquals(1, count?.onTape)
      assertEquals(2, count?.tapeTotal)
    }

  @Test
  fun taping_theTapesOwnVideoFailsToPrepare_theWholeAddIsGivenUp() =
    test {
      val tape = tapeOfVideos(0)
      val model = model()
      val events = eventsOf(model)
      model.addTo(tape.id)
      runCurrent()
      pick(model, 5)
      model.confirm()
      runCurrent()
      val held =
        prepare.current.value
          .first()
          .part

      // The queue undoes the add, which takes every added video off and names each as failed.
      prepare.finish(ready = emptyList(), failed = prepare.partsOf() - held)
      runCurrent()

      assertEquals(listOf<Event>(Event.AllFailed), events)
      assertNull(model.state.value.taping)
    }

  @Test
  fun keepBrowsing_thenASecondAdd_theFirstBatchNeitherCountsNorEndsTheSecond() =
    test {
      val model = model()
      val events = eventsOf(model)
      model.startSelecting()
      pick(model, 1, 2)
      model.confirm()
      runCurrent()
      val first = prepare.batch
      val firstParts = prepare.partsOf(first)
      model.keepBrowsing()
      runCurrent()
      model.startSelecting()
      pick(model, 3, 4, 5)

      model.confirm()
      runCurrent()
      prepare.progress(firstParts[0], PrepareProgress.Copying(0.9f))
      runCurrent()

      assertEquals(
        3,
        model.state.value.taping
          ?.of,
      )
      assertEquals(
        0f,
        model.state.value.taping
          ?.fraction,
      )

      prepare.finish(of = first)
      runCurrent()

      assertTrue(model.state.value.taping != null)
      assertEquals(emptyList(), events)

      prepare.finish()
      runCurrent()

      assertTrue(events.single() is Event.Taped)
    }

  private suspend fun TestScope.nearlyFullTapeAndTwoPicked(): VideoGridModel {
    val tape = tapeOfVideos(0, 3)
    val model = model()
    model.addTo(tape.id)
    runCurrent()
    pick(model, 5, 6)
    // The tape fills from somewhere else after the picks were checked, so one of them is left off.
    addParts(tape, List(TapeLimits.MostVideos - 3) { VideoRef.Uri("content://other/$it") })
    prepare.hold = CompletableDeferred()
    return model
  }

  @Test
  fun cancelTaping_whileTheAddIsBeingMadeAndSomeAreLeftOff_cancelsTheBatch() =
    test {
      val model = nearlyFullTapeAndTwoPicked()
      val events = eventsOf(model)
      model.confirm()
      runCurrent()

      model.cancelTaping()
      prepare.hold?.complete(Unit)
      runCurrent()

      assertEquals(listOf(prepare.batch), prepare.cancelled)
      assertEquals(listOf<Event>(Event.Cancelled), events)
      assertNull(model.state.value.overLimit)
    }

  @Test
  fun keepBrowsing_whileTheAddIsBeingMadeAndSomeAreLeftOff_stillNamesThem() =
    test {
      val model = nearlyFullTapeAndTwoPicked()
      model.confirm()
      runCurrent()

      model.keepBrowsing()
      prepare.hold?.complete(Unit)
      runCurrent()

      assertEquals(
        listOf(fake.videos[6].video),
        model.state.value.overLimit
          ?.leftOff,
      )
    }

  @Test
  fun taping_everyCopyFailsBehindTheLeftOffDialog_neverShelvesTheTapeThatIsGone() =
    test {
      prepare.queuesHeld = false
      val model = nearlyFullTapeAndTwoPicked()
      prepare.hold = null
      val events = eventsOf(model)
      model.confirm()
      runCurrent()
      assertEquals(
        1,
        model.state.value.overLimit
          ?.fit,
      )
      assertEquals(
        true,
        model.state.value.overLimit
          ?.endsTaping,
      )

      prepare.finish(ready = emptyList(), failed = prepare.partsOf())
      runCurrent()
      model.dismissOverLimit()
      runCurrent()

      assertEquals(listOf<Event>(Event.AllFailed), events)
    }

  @Test
  fun keepBrowsing_whenAddingToATape_closesTheGridWithoutPlayingIt() =
    test {
      val tape = tapeOfVideos(0, 3)
      val model = model()
      val events = eventsOf(model)
      model.addTo(tape.id)
      runCurrent()
      pick(model, 5)
      model.confirm()
      runCurrent()

      model.keepBrowsing()
      runCurrent()

      assertEquals(listOf<Event>(Event.Leave), events)
    }

  @Test
  fun keepBrowsing_whileAddingToATapeIsBeingCommitted_theCommitIsNotCut() =
    test {
      val tape = tapeOfVideos(0, 3)
      val model = model()
      model.addTo(tape.id)
      runCurrent()
      pick(model, 5)
      prepare.hold = CompletableDeferred()
      model.confirm()
      runCurrent()

      model.keepBrowsing()
      // Leaving the grid clears the Model, which cancels its scope.
      model.viewModelScope.cancel()
      prepare.hold?.complete(Unit)
      runCurrent()

      assertEquals(
        listOf(0, 3, 5).map { fake.videos[it].video },
        repository.current
          .single()
          .parts
          .map { it.video },
      )
    }

  @Test
  fun cancelTaping_whileANewTapeIsBeingCommittedWithNoBatch_takesTheTapeBack() =
    test {
      prepare.queues = false
      val model = model()
      val events = eventsOf(model)
      model.startSelecting()
      pick(model, 1, 2)
      prepare.hold = CompletableDeferred()
      model.confirm()
      runCurrent()

      model.cancelTaping()
      prepare.hold?.complete(Unit)
      runCurrent()

      assertEquals(emptyList(), repository.current)
      assertEquals(listOf<Event>(Event.Cancelled), events)
    }

  @Test
  fun keepBrowsing_thenASecondAdd_theFirstRunsLeftOffDoesNotClearTheSecondsCard() =
    test {
      val tape = tapeOfVideos(0, 3)
      val model = model()
      val events = eventsOf(model)
      model.addTo(tape.id)
      runCurrent()
      pick(model, 5, 6)
      addParts(tape, List(TapeLimits.MostVideos - 3) { VideoRef.Uri("content://other/$it") })
      val first = CompletableDeferred<Unit>()
      prepare.hold = first
      model.confirm()
      runCurrent()
      model.keepBrowsing()
      pick(model, 7)
      prepare.hold = null
      model.confirm()
      runCurrent()
      val second = prepare.batch

      first.complete(Unit)
      runCurrent()

      assertTrue(model.state.value.taping != null)
      assertEquals(
        Proceed.Nothing,
        model.state.value.overLimit
          ?.proceed,
      )
      assertEquals(
        false,
        model.state.value.overLimit
          ?.endsTaping,
      )

      prepare.finish(of = second)
      runCurrent()

      assertNull(model.state.value.taping)
      assertEquals(listOf<Event>(Event.Leave, Event.Leave), events)
    }

  @Test
  fun keepBrowsing_thenTheLeftOffDialogIsClosed_onlyClosesIt() =
    test {
      val model = nearlyFullTapeAndTwoPicked()
      val events = eventsOf(model)
      model.confirm()
      runCurrent()
      model.keepBrowsing()
      prepare.hold?.complete(Unit)
      runCurrent()

      model.dismissOverLimit()
      runCurrent()

      assertNull(model.state.value.overLimit)
      assertEquals(listOf<Event>(Event.Leave), events)
    }

  @Test
  fun taping_theSystemStopsTheCopiesBehindTheDialog_doesNotSayTheyCannotBePlayed() =
    test {
      val model = nearlyFullTapeAndTwoPicked()
      prepare.hold = null
      val events = eventsOf(model)
      model.confirm()
      runCurrent()

      prepare.stop()
      runCurrent()
      model.dismissOverLimit()
      runCurrent()

      assertEquals(listOf<Event>(Event.Leave), events)
    }
}
