package com.pocketvcr.feature.library.ui.shelf

import com.pocketvcr.core.data.tape.addVideo
import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.membership.Gate
import com.pocketvcr.core.model.membership.GuestLimits
import com.pocketvcr.core.model.membership.Standing
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.TapeLimits
import com.pocketvcr.core.model.tape.prepare.PrepareBatch
import com.pocketvcr.core.model.tape.prepare.PrepareProgress
import com.pocketvcr.core.model.tape.prepare.PreparingPart
import com.pocketvcr.core.model.tape.shelf.ShelfNotice
import com.pocketvcr.core.model.tape.tape
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.feature.library.ui.common.FailedAdds
import com.pocketvcr.feature.library.ui.common.SleeveLine
import com.pocketvcr.feature.library.ui.common.secondLineDanger
import com.pocketvcr.feature.library.ui.shelf.ShelfModel.Event
import com.pocketvcr.testing.collected
import com.pocketvcr.ui.sleeve.SleeveBlock
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes

internal class ShelfModelSeveralTest : ShelfModelTestBase() {
  private suspend fun shelve(
    count: Int,
    id: String = "several",
  ): Tape = tape(*Array(count) { VideoRef.File("$id-$it.mp4") }, id = id).also { repository.restore(it) }

  private fun failed(
    made: Tape,
    part: String,
  ) = PreparingPart(
    PrepareBatch(1),
    made.id,
    PartId(part),
    PrepareProgress.Failed(MediaError.Unknown("x")),
  )

  @Test
  fun summary_tapeOfSeveral_cutsOneBlockPerVideoAndCountsThem() =
    test {
      val made = shelve(5)

      val summary =
        model()
          .state.value.summaries
          .getValue(made.id)

      assertEquals(List(5) { SleeveBlock.State.Ready }, summary.blocks?.map { it.state })
      assertEquals(SleeveLine.Videos(5), summary.line)
      assertEquals(5.minutes, summary.running)
    }

  @Test
  fun summary_tapeOfOneWholeVideo_isDrawnAsItAlwaysWas() =
    test {
      val made = shelve(1)

      val summary =
        model()
          .state.value.summaries
          .getValue(made.id)

      assertNull(summary.blocks)
      assertNull(summary.line)
      assertEquals(1.minutes, summary.running)
    }

  @Test
  fun summary_videosStillBeingMadeReady_saysHowManyAreAndLeavesTheOthersOpen() =
    test {
      val made = shelve(5)
      repository.setReady(made.id, made.parts[3].id, false)
      repository.setReady(made.id, made.parts[4].id, false)

      val summary =
        model()
          .state.value.summaries
          .getValue(repository.current.single().id)

      assertEquals(SleeveLine.Ready(3, 5), summary.line)
      assertEquals(
        listOf(
          SleeveBlock.State.Ready,
          SleeveBlock.State.Ready,
          SleeveBlock.State.Ready,
          SleeveBlock.State.NotReady,
          SleeveBlock.State.NotReady,
        ),
        summary.blocks?.map { it.state },
      )
      assertEquals(3.minutes, summary.running)
    }

  @Test
  fun summary_videoMarkedReadyWhoseCopyFailedOnTheTape_isNotCountedReadyNorAsLeftOff() =
    test {
      val made = shelve(3)
      prepare.current.value =
        listOf(PreparingPart(PrepareBatch(1), made.id, made.parts[1].id, PrepareProgress.Failed(MediaError.NoSpace)))

      val summary =
        model()
          .state.value.summaries
          .getValue(made.id)

      assertEquals(SleeveLine.Uncopied(1, 3), summary.line)
      assertEquals(
        listOf(
          SleeveBlock.State.Ready,
          SleeveBlock.State.NotReady,
          SleeveBlock.State.Ready,
        ),
        summary.blocks?.map {
          it.state
        },
      )
      assertEquals(0, summary.notAdded)
    }

  @Test
  fun summary_tapeWhoseCopiesAllFailed_saysTheyCouldNotBeMadeNotThatTheyAreBeingMade() =
    test {
      val made = shelve(3)
      prepare.current.value = made.parts.map { failed(made, it.id.value) }

      val summary =
        model()
          .state.value.summaries
          .getValue(made.id)

      assertEquals(SleeveLine.Uncopied(3, 3), summary.line)
      assertTrue(summary.secondLineDanger)
    }

  @Test
  fun summary_oneCopyFailedAndOneBeingMade_countsTheReadyOnes() =
    test {
      val made = shelve(3)
      prepare.current.value =
        listOf(
          failed(made, made.parts[0].id.value),
          PreparingPart(PrepareBatch(1), made.id, made.parts[1].id, PrepareProgress.Copying(0.5f)),
        )

      val summary =
        model()
          .state.value.summaries
          .getValue(made.id)

      assertEquals(SleeveLine.Ready(1, 3), summary.line)
    }

  @Test
  fun summary_videosMarkedReadyWhoseCopiesAreWaitedFor_areNotCountedReady() =
    test {
      val made = shelve(3)
      prepare.current.value =
        listOf(
          PreparingPart(PrepareBatch(1), made.id, made.parts[0].id, PrepareProgress.Ready),
          PreparingPart(PrepareBatch(1), made.id, made.parts[1].id, PrepareProgress.Copying(0.2f)),
          PreparingPart(PrepareBatch(1), made.id, made.parts[2].id, PrepareProgress.Waiting),
        )

      val summary =
        model()
          .state.value.summaries
          .getValue(made.id)

      assertEquals(SleeveLine.Ready(1, 3), summary.line)
    }

  @Test
  fun summaries_aCopyFinishesWithNothingElseChanging_countsItReady() =
    test {
      val made = shelve(2)
      prepare.current.value =
        listOf(PreparingPart(PrepareBatch(1), made.id, made.parts[1].id, PrepareProgress.Copying(0.2f)))
      val model = model()
      val before = model.state.value.summaries

      prepare.current.value =
        listOf(PreparingPart(PrepareBatch(1), made.id, made.parts[1].id, PrepareProgress.Ready))
      runCurrent()

      assertEquals(SleeveLine.Ready(1, 2), before.getValue(made.id).line)
      assertEquals(
        SleeveLine.Videos(2),
        model.state.value.summaries
          .getValue(made.id)
          .line,
      )
    }

  @Test
  fun summary_tapeThatLostSome_saysSoGreysTheBlockAndLeavesOutItsTime() =
    test {
      val made = shelve(5)
      access.gone = setOf(made.parts[1].video)

      val model = model()
      val summary =
        model.state.value.summaries
          .getValue(made.id)

      assertEquals(SleeveLine.Missing(1, 5), summary.line)
      assertEquals(SleeveBlock.State.Missing, summary.blocks?.get(1)?.state)
      assertEquals(4.minutes, summary.running)
      assertTrue(
        model.state.value.missing
          .isEmpty(),
      )
    }

  @Test
  fun play_tapeThatLostSome_opensAndPlays() =
    test {
      val made = shelve(3)
      access.gone = setOf(made.parts[0].video)
      val model = model()
      val events = collected(model.events)

      model.play(made.id)
      runCurrent()

      assertEquals(listOf<Event>(Event.Play(made.id)), events)
    }

  @Test
  fun play_tapeThatLostAll_asksAsItAlwaysDid() =
    test {
      val made = shelve(3)
      access.gone = made.parts.map { it.video }.toSet()
      val model = model()
      val events = collected(model.events)

      model.play(made.id)
      runCurrent()

      assertEquals(setOf(made.id), model.state.value.missing)
      assertEquals(
        made.id,
        model.state.value.asking
          ?.id,
      )
      assertTrue(events.isEmpty())
    }

  @Test
  fun notAdded_failureNotYetSeen_isCountedForItsTape() =
    test {
      val made = shelve(4)
      prepare.current.value = listOf(failed(made, "left-off"))

      val state = model().state.value

      assertEquals(1, state.summaries.getValue(made.id).notAdded)
    }

  @Test
  fun notAdded_videoOnTheTapeWhoseCopyFailed_isNotCountedAsLeftOff() =
    test {
      val made = shelve(3)
      val uncopied = made.parts[1].id
      repository.setReady(made.id, uncopied, false)
      prepare.current.value = listOf(failed(made, uncopied.value))

      val state = model().state.value

      val summary = state.summaries.getValue(state.tapes.single().id)
      assertEquals(0, summary.notAdded)
      assertEquals(SleeveLine.Uncopied(1, 3), summary.line)
    }

  @Test
  fun notAdded_listOpened_isClearedWithoutDismissingTheEntry() =
    test {
      val made = shelve(4)
      prepare.current.value = listOf(failed(made, "left-off"))
      val model = model()

      model.seeFailures(made.id)
      runCurrent()

      assertEquals(
        0,
        model.state.value
          .summaries
          .getValue(made.id)
          .notAdded,
      )
      assertTrue(prepare.dismissed.isEmpty())
    }

  @Test
  fun notAdded_anotherFailureAfterTheListWasOpened_isCountedAgain() =
    test {
      val made = shelve(4)
      prepare.current.value = listOf(failed(made, "first"))
      val model = model()
      model.seeFailures(made.id)
      runCurrent()

      prepare.current.value = listOf(failed(made, "first"), failed(made, "second"))
      runCurrent()

      assertEquals(
        1,
        model.state.value
          .summaries
          .getValue(made.id)
          .notAdded,
      )
    }

  @Test
  fun trim_tapeOfOneWhoseVideoIsGone_opensNothing() =
    test {
      val made = shelve(1)
      access.gone = setOf(made.parts.single().video)
      val model = model()
      val events = collected(model.events)
      model.resume()
      runCurrent()

      model.trim(made.id)
      runCurrent()

      assertTrue(events.none { it is Event.OpenTrim })
    }

  @Test
  fun trim_tapeOfOneWhoseVideoIsNotReady_opensNothing() =
    test {
      val made = shelve(1)
      repository.setReady(made.id, made.parts.single().id, false)
      val model = model()
      val events = collected(model.events)

      model.trim(made.id)
      runCurrent()

      assertTrue(events.none { it is Event.OpenTrim })
    }

  @Test
  fun trim_tapeOfOne_opensItsOnePart() =
    test {
      val made = shelve(1)
      val model = model()
      val events = collected(model.events)

      model.trim(made.id)
      runCurrent()

      assertEquals(listOf<Event>(Event.OpenTrim(made.id, made.parts.single().id)), events)
    }

  @Test
  fun trim_tapeOfSeveral_doesNothing() =
    test {
      val made = shelve(3)
      val model = model()
      val events = collected(model.events)

      model.trim(made.id)
      runCurrent()

      assertTrue(events.isEmpty())
    }

  @Test
  fun addVideos_roomOnTheShelf_opensTheGridForTheTape() =
    test {
      val made = shelve(2)
      val model = model()
      val events = collected(model.events)

      model.addVideos(made.id)
      runCurrent()

      assertEquals(listOf<Event>(Event.OpenGridFor(made.id)), events)
    }

  @Test
  fun addVideos_guestWithAFullShelf_opensTheGate() =
    test {
      val made = shelve(GuestLimits.ShelfVideos)
      membership.standing.value = Standing()
      val model = model()
      val events = collected(model.events)

      model.addVideos(made.id)
      runCurrent()

      assertEquals(1, events.size)
      assertIs<Event.OpenGate>(events.single())
      assertEquals(Gate.Shelf, (events.single() as Event.OpenGate).gate)
    }

  @Test
  fun notAdded_failedVideosOfSeveralTapes_areCountedForEach() {
    val a = tape(VideoRef.File("a.mp4"), id = "a")
    val b = tape(VideoRef.File("b.mp4"), id = "b")
    val failed = mapOf(a.id to setOf(PartId("x")), b.id to setOf(PartId("y"), PartId("z")))

    assertEquals(listOf(1, 2), listOf(a, b).map(FailedAdds(failed)::notAddedTo))
    assertEquals(listOf(0, 2), listOf(a, b).map(FailedAdds(failed, seen = setOf(PartId("x")))::notAddedTo))
  }

  @Test
  fun notice_thatATapeBeingMadeIsGone_isSaidOnce() =
    test {
      val model = model()
      val events = collected(model.events)

      notices.post(ShelfNotice.NoneCouldBePlayed)
      runCurrent()

      assertEquals(1, events.count { it == Event.Noticed(ShelfNotice.NoneCouldBePlayed) })
    }

  @Test
  fun restore_onAGuestsShelfThatFilledUpMeanwhile_isRefusedAndTheTapeIsDiscarded() =
    test {
      membership.standing.value = Standing()
      val removed = repository.addVideo(VideoRef.File("removed.mp4"), length)
      repeat(GuestLimits.ShelfVideos - 1) { repository.addVideo(VideoRef.File("kept-$it.mp4"), length) }
      val model = model()
      val events = collected(model.events)
      model.remove(removed.id)
      runCurrent()
      repository.addVideo(VideoRef.File("added.mp4"), length)

      model.restore(removed)
      runCurrent()

      assertEquals(GuestLimits.ShelfVideos, repository.current.sumOf { it.parts.size })
      assertTrue(repository.current.none { it.id == removed.id })
      assertEquals(1, events.count { it == Event.NotRestored })
      assertEquals(listOf(removed.id), repository.discarded.map { it.id })
    }

  @Test
  fun restore_onAMembersShelf_isNeverRefused() =
    test {
      val removed = repository.addVideo(VideoRef.File("removed.mp4"), length)
      repeat(GuestLimits.ShelfVideos) { repository.addVideo(VideoRef.File("kept-$it.mp4"), length) }
      val model = model()
      val events = collected(model.events)
      model.remove(removed.id)
      runCurrent()

      model.restore(removed)
      runCurrent()

      assertTrue(repository.current.any { it.id == removed.id })
      assertEquals(0, events.count { it == Event.NotRestored })
    }

  @Test
  fun restore_onAShelfOverTheLimitAfterARefund_putsTheTapeBack() =
    test {
      membership.standing.value = Standing()
      val removed = repository.addVideo(VideoRef.File("removed.mp4"), length)
      repeat(GuestLimits.ShelfVideos + 2) { repository.addVideo(VideoRef.File("kept-$it.mp4"), length) }
      val model = model()
      val events = collected(model.events)
      model.remove(removed.id)
      runCurrent()

      model.restore(removed)
      runCurrent()

      assertTrue(repository.current.any { it.id == removed.id })
      assertEquals(0, events.count { it == Event.NotRestored })
    }

  @Test
  fun restore_ofTwoTapesOnAShelfOverTheLimit_putsBothBackInEitherOrder() =
    test {
      membership.standing.value = Standing()
      val first = repository.addVideo(VideoRef.File("first.mp4"), length)
      val second = repository.addVideo(VideoRef.File("second.mp4"), length)
      repeat(GuestLimits.ShelfVideos) { repository.addVideo(VideoRef.File("kept-$it.mp4"), length) }
      val model = model()
      model.remove(first.id)
      runCurrent()
      model.remove(second.id)
      runCurrent()

      model.restore(first)
      runCurrent()
      model.restore(second)
      runCurrent()

      assertEquals(GuestLimits.ShelfVideos + 2, repository.current.size)
    }

  @Test
  fun restore_ofTwoTapesOnAShelfOverTheLimit_putsBothBackInTheOtherOrderToo() =
    test {
      membership.standing.value = Standing()
      val first = repository.addVideo(VideoRef.File("first.mp4"), length)
      val second = repository.addVideo(VideoRef.File("second.mp4"), length)
      repeat(GuestLimits.ShelfVideos) { repository.addVideo(VideoRef.File("kept-$it.mp4"), length) }
      val model = model()
      model.remove(first.id)
      runCurrent()
      model.remove(second.id)
      runCurrent()

      model.restore(second)
      runCurrent()
      model.restore(first)
      runCurrent()

      assertEquals(GuestLimits.ShelfVideos + 2, repository.current.size)
    }

  @Test
  fun restore_afterAnotherOfferClosed_stillPutsTheTapeBackOnAShelfOverTheLimit() =
    test {
      membership.standing.value = Standing()
      val first = repository.addVideo(VideoRef.File("first.mp4"), length)
      val second = repository.addVideo(VideoRef.File("second.mp4"), length)
      repeat(GuestLimits.ShelfVideos) { repository.addVideo(VideoRef.File("kept-$it.mp4"), length) }
      val model = model()
      val events = collected(model.events)
      model.remove(first.id)
      runCurrent()
      advanceTimeBy(TapeLimits.UndoWindow / 2)
      model.remove(second.id)
      runCurrent()
      // The first offer lapses, and the second is still open.
      advanceTimeBy(TapeLimits.UndoWindow / 2 + 1.milliseconds)

      model.restore(second)
      runCurrent()

      assertTrue(repository.current.any { it.id == second.id })
      assertEquals(0, events.count { it == Event.NotRestored })
    }
}
