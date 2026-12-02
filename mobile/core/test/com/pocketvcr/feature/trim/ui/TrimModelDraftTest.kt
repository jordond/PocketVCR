package com.pocketvcr.feature.trim.ui

import com.pocketvcr.core.model.tape.FrameGrid
import com.pocketvcr.core.model.tape.TapeLimits
import com.pocketvcr.feature.trim.ui.TrimModel.Event
import com.pocketvcr.feature.trim.ui.components.TabDrag
import com.pocketvcr.feature.trim.ui.components.TrimScale
import com.pocketvcr.ui.trim.TrimTab
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

internal class TrimModelDraftTest : TrimModelTestBase() {
  @Test
  fun stampStart_atThePlace_setsTheStartAndNothingElse() =
    test {
      val model = open(shelve(), at = 114.seconds)
      val seeks = player.seeks.size

      model.stamp(TrimTab.Start)

      assertEquals(114.seconds, model.draft().from)
      assertEquals(4.minutes, model.draft().to)
      assertEquals(114.seconds, model.state.value.place)
      assertEquals(seeks, player.seeks.size)
      assertEquals(1, player.clips.size)
      assertTrue(player.steps.isEmpty())
      assertFalse(model.state.value.playing)
    }

  @Test
  fun stampEnd_atThePlace_setsTheEndAndNothingElse() =
    test {
      val model = open(shelve(), at = 126.seconds)

      model.stamp(TrimTab.End)

      assertEquals(126.seconds + Frame, model.draft().to)
      assertEquals(126.seconds, model.draft().at(TrimTab.End))
      assertEquals(0.seconds, model.draft().from)
      assertEquals(126.seconds, model.state.value.place)
    }

  @Test
  fun stamp_placeBetweenFrames_snapsToTheFrameGrid() =
    test {
      val model = open(shelve(), at = 114.seconds + 10.milliseconds)

      model.stamp(TrimTab.Start)

      assertEquals(114.seconds, model.draft().from)
    }

  @Test
  fun stamp_startThenEnd_makesThePartAndSaysItGoesOnTheTape() =
    test {
      val model = open(shelve(), at = 114.seconds)
      assertEquals(TrimStatus.Whole, model.state.value.status)

      model.stamp(TrimTab.Start)
      assertEquals(TrimStatus.StartSet, model.state.value.status)

      model.moveTo(126.seconds)
      model.stamp(TrimTab.End)

      assertEquals(TrimStatus.Both, model.state.value.status)
      assertEquals(12.seconds + Frame, model.draft().part)
    }

  @Test
  fun stampStart_withinTheMinimumOfTheEnd_stopsAndSaysTheShortestPart() =
    test {
      val model = open(shelve(), at = 126.seconds)
      model.stamp(TrimTab.End)

      model.moveTo(125.seconds)
      model.stamp(TrimTab.Start)

      assertEquals(124.seconds + Frame, model.draft().from)
      assertEquals(TapeLimits.ShortestPart, model.draft().part)
      assertEquals(TrimStatus.Minimum, model.state.value.status)
    }

  @Test
  fun stampEnd_withinTheMinimumOfTheStart_stopsAndSaysTheShortestPart() =
    test {
      val model = open(shelve(), at = 114.seconds)
      model.stamp(TrimTab.Start)

      model.moveTo(115.seconds)
      model.stamp(TrimTab.End)

      assertEquals(116.seconds, model.draft().to)
      assertEquals(TrimStatus.Minimum, model.state.value.status)
    }

  @Test
  fun stampEnd_beforeTheStartEntirely_stopsAtTheMinimum() =
    test {
      val model = open(shelve(), at = 114.seconds)
      model.stamp(TrimTab.Start)

      model.moveTo(20.seconds)
      model.stamp(TrimTab.End)

      assertEquals(116.seconds, model.draft().to)
    }

  @Test
  fun stampStart_afterTheEntireEnd_stopsAtTheMinimum() =
    test {
      val model = open(shelve(), at = 126.seconds)
      model.stamp(TrimTab.End)

      model.moveTo(200.seconds)
      model.stamp(TrimTab.Start)

      assertEquals(124.seconds + Frame, model.draft().from)
    }

  @Test
  fun stampEnd_onTheLastFrameOfTheVideo_keepsThatFrameAndStoresNoEnd() =
    test {
      val made = shelve()
      val model = open(made, at = 4.minutes - Frame)
      model.stamp(TrimTab.Start)
      model.moveTo(4.minutes - Frame)

      model.stamp(TrimTab.End)
      model.keep()
      runCurrent()

      assertEquals(4.minutes, model.draft().to)
      assertNull(part(made).to)
    }

  @Test
  fun stampEnd_aFrameOnScreen_isTheLastFrameKept() =
    test {
      val model = open(shelve(), at = 126.seconds)

      model.stamp(TrimTab.End)

      assertEquals(126.seconds, model.draft().at(TrimTab.End))
      assertEquals(126.seconds + Frame, model.draft().to)
    }

  @Test
  fun stampEnd_atTheEndOfTheVideo_saysThatIsTheEnd() =
    test {
      val model = open(shelve(), at = 4.minutes)

      model.stamp(TrimTab.End)

      assertEquals(4.minutes, model.draft().to)
      assertEquals(TrimStatus.VideoEnd, model.state.value.status)
    }

  @Test
  fun stampStart_atTheStartOfTheVideo_leavesTheStartUntrimmed() =
    test {
      val model = open(shelve(), at = 0.seconds)

      model.stamp(TrimTab.Start)

      assertTrue(model.draft().whole)
      assertFalse(model.state.value.changed)
    }

  @Test
  fun stamp_beforeTheVideoIsReady_doesNothing() =
    test {
      val made = shelve(copied = false)
      prepare.copyGate = CompletableDeferred()
      val model = open(made)

      model.stamp(TrimTab.Start)

      assertTrue(model.draft().whole)
    }

  @Test
  fun statusAfterAStamp_clearsWhenThePictureMoves() =
    test {
      val model = open(shelve(), at = 126.seconds)
      model.stamp(TrimTab.End)
      model.moveTo(125.seconds)
      model.stamp(TrimTab.Start)
      assertEquals(TrimStatus.Minimum, model.state.value.status)

      model.moveTo(60.seconds)

      assertEquals(TrimStatus.Both, model.state.value.status)
    }

  @Test
  fun canKeep_untouched_isFalse() =
    test {
      assertFalse(open(shelve()).state.value.canKeep)
    }

  @Test
  fun canKeep_afterAChange_isTrue() =
    test {
      val model = open(shelve(), at = 114.seconds)

      model.stamp(TrimTab.Start)

      assertTrue(model.state.value.changed)
      assertTrue(model.state.value.canKeep)
    }

  @Test
  fun canKeep_changeUndoneByHand_isFalseAgain() =
    test {
      val model = open(shelve(), at = 114.seconds)
      model.stamp(TrimTab.Start)

      model.moveTo(0.seconds)
      model.stamp(TrimTab.Start)

      assertFalse(model.state.value.canKeep)
    }

  @Test
  fun wholeVideo_withATrim_clearsTheDraftAndNothingIsWrittenYet() =
    test {
      val made = shelve()
      repository.setTrim(made.id, made.parts[0].id, 10.seconds, 50.seconds)
      val model = open(made)

      model.wholeVideo()

      assertTrue(model.draft().whole)
      assertTrue(model.state.value.canKeep)
      assertEquals(10.seconds, part(made).from)
      assertEquals(50.seconds, part(made).to)
    }

  @Test
  fun wholeVideo_withNoTrim_doesNothing() =
    test {
      val model = open(shelve())

      model.wholeVideo()

      assertFalse(model.state.value.canKeep)
    }

  @Test
  fun keep_aChange_writesTheTrimOnceAndLeaves() =
    test {
      val made = shelve()
      val model = open(made, at = 114.seconds)
      val events = eventsOf(model)
      model.stamp(TrimTab.Start)
      model.moveTo(126.seconds)
      model.stamp(TrimTab.End)

      model.keep()
      model.keep()
      runCurrent()

      assertEquals(114.seconds, part(made).from)
      assertEquals(126.seconds + Frame, part(made).to)
      assertEquals(listOf<Event>(Event.Leave), events)
    }

  @Test
  fun keep_nothingWrittenBeforeIt_theShelfIsUntouchedWhileDragging() =
    test {
      val made = shelve()
      val model = open(made, at = 114.seconds)

      model.stamp(TrimTab.Start)
      model.moveTab(TrimTab.End, 126.seconds)

      assertNull(part(made).from)
      assertNull(part(made).to)
    }

  @Test
  fun keep_endAtTheEndOfTheVideo_storesAnUnboundedEnd() =
    test {
      val made = shelve()
      val model = open(made, at = 114.seconds)
      model.stamp(TrimTab.Start)

      model.keep()
      runCurrent()

      assertEquals(114.seconds, part(made).from)
      assertNull(part(made).to)
    }

  @Test
  fun keep_wholeVideoAfterATrim_clearsTheStoredTrim() =
    test {
      val made = shelve()
      repository.setTrim(made.id, made.parts[0].id, 10.seconds, 50.seconds)
      val model = open(made)
      model.wholeVideo()

      model.keep()
      runCurrent()

      assertNull(part(made).from)
      assertNull(part(made).to)
    }

  @Test
  fun keep_trimThatDidNotFit_writesTheFittedTrim() =
    test {
      val made = shelve()
      repository.setTrim(made.id, made.parts[0].id, 10.seconds, 50.seconds)
      probes(30.seconds)
      copies.store(made.parts[0].video, info(30.seconds))
      val model = open(made)

      model.keep()
      runCurrent()

      assertEquals(10.seconds, part(made).from)
      assertNull(part(made).to)
    }

  @Test
  fun keep_nothingToKeep_writesNothingAndStays() =
    test {
      val made = shelve()
      val model = open(made)
      val events = eventsOf(model)

      model.keep()
      runCurrent()

      assertTrue(events.isEmpty())
      assertNull(part(made).from)
    }

  @Test
  fun keep_firstVideoStartCut_isAChangeToTheTapesFirstVideo() =
    test {
      val made = shelve(count = 2)
      val model = open(made, index = 0, at = 20.seconds)
      model.stamp(TrimTab.Start)

      model.keep()
      runCurrent()

      assertEquals(
        20.seconds,
        repository.current
          .single()
          .parts[0]
          .from,
      )
      assertNull(
        repository.current
          .single()
          .parts[1]
          .from,
      )
    }

  @Test
  fun moveTab_dragged_movesTheTabAndTheBarIsTheOnlyPlaceItShows() =
    test {
      val model = open(shelve())

      model.moveTab(TrimTab.Start, 20.seconds)
      model.moveTab(TrimTab.End, 100.seconds)

      assertEquals(20.seconds, model.draft().from)
      assertEquals(100.seconds + Frame, model.draft().to)
    }

  @Test
  fun moveTab_draggedOnAgainstTheMinimum_stopsAndKeepsSayingSoWhilePictureFollows() =
    test {
      val model = open(shelve())
      model.moveTab(TrimTab.End, 100.seconds)
      val drag =
        TabDrag(model.draft(), TrimTab.Start, TrimScale(Duration.ZERO, model.state.value.length), trackPx = 240f)

      repeat(2) {
        val move = drag.move(500f)
        model.moveTab(TrimTab.Start, move.at, move.stop)
      }

      assertEquals(98.seconds + Frame, model.draft().from)
      assertEquals(98.seconds + Frame, model.state.value.place)
      assertEquals(TrimStatus.Minimum, model.state.value.status)
      assertEquals(98.seconds + Frame, player.seeks.last())
    }

  @Test
  fun moveTab_draggedBackOffTheMinimum_saysItNoMore() =
    test {
      val model = open(shelve())
      model.moveTab(TrimTab.End, 100.seconds)
      val drag =
        TabDrag(model.draft(), TrimTab.Start, TrimScale(Duration.ZERO, model.state.value.length), trackPx = 240f)
      drag.move(500f).let { model.moveTab(TrimTab.Start, it.at, it.stop) }

      drag.move(-10f).let { model.moveTab(TrimTab.Start, it.at, it.stop) }

      assertNull(model.state.value.notice)
    }

  @Test
  fun moveTab_dragged_theImageFollowsTheTab() =
    test {
      val model = open(shelve())

      model.moveTab(TrimTab.Start, 20.seconds)

      assertEquals(20.seconds, model.state.value.place)
      assertEquals(20.seconds, player.seeks.last())
    }

  @Test
  fun moveTab_toTheEndOfTheVideo_saysThatIsTheEnd() =
    test {
      val model = open(shelve())
      model.moveTab(TrimTab.End, 100.seconds)

      model.moveTab(TrimTab.End, 9.minutes)

      assertEquals(4.minutes, model.draft().to)
      assertEquals(TrimStatus.VideoEnd, model.state.value.status)
    }

  @Test
  fun nudge_aScreenReaderSwipe_movesATabOneSecond() =
    test {
      val model = open(shelve())
      model.moveTab(TrimTab.Start, 114.seconds)

      model.nudge(TrimTab.Start, TrimWay.On)
      assertEquals(115.seconds, model.draft().from)

      model.nudge(TrimTab.Start, TrimWay.Back)
      model.nudge(TrimTab.Start, TrimWay.Back)
      assertEquals(113.seconds, model.draft().from)
    }

  @Test
  fun nudge_endTab_movesOneSecond() =
    test {
      val model = open(shelve())
      model.moveTab(TrimTab.End, 126.seconds)

      model.nudge(TrimTab.End, TrimWay.Back)

      assertEquals(125.seconds + Frame, model.draft().to)
    }

  @Test
  fun draft_everyMove_staysOnTheFrameGridAndNeverUnderTheMinimum() =
    test {
      val model = open(shelve())
      val times = listOf(0, 1, 5, 119, 120, 121, 238, 239, 240, 300).map { it.seconds + 7.milliseconds }

      times.forEach { start ->
        times.forEach { end ->
          model.moveTab(TrimTab.Start, start)
          model.moveTab(TrimTab.End, end)
          val draft = model.draft()
          assertTrue(draft.part >= TapeLimits.ShortestPart, "$start $end -> $draft")
          assertTrue(draft.from >= 0.seconds && draft.to <= 4.minutes, "$start $end -> $draft")
          assertEquals(FrameGrid.snap(draft.from), draft.from)
          assertEquals(FrameGrid.snap(draft.to), draft.to)
        }
      }
    }
}
