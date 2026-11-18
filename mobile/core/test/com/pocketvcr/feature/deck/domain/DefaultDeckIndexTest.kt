package com.pocketvcr.feature.deck.domain

import com.pocketvcr.core.domain.deck.DeckEvent
import com.pocketvcr.core.domain.deck.DeckSettings
import com.pocketvcr.core.domain.deck.Direction
import com.pocketvcr.core.domain.deck.Transport
import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.core.domain.tape.PartToPlay
import com.pocketvcr.core.domain.tape.TapePart
import com.pocketvcr.core.domain.tape.wholeVideo
import com.pocketvcr.core.platform.media.FakeTapePlayer
import com.pocketvcr.core.platform.media.TapeEdge
import com.pocketvcr.core.platform.media.TapePlayerEvent
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.math.absoluteValue
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** Four videos of 2, 1, 5 and 2 minutes, so the index marks are at 0, 2, 3 and 8 minutes. */
private val Four: List<PartToPlay> =
  listOf(2.minutes, 1.minutes, 5.minutes, 2.minutes).mapIndexed { i, length ->
    PartToPlay.original(wholeVideo(PartId("p$i"), DefaultDeckTestBase.Video, length))
  }

private val Marks = listOf(Duration.ZERO, 2.minutes, 3.minutes, 8.minutes)

@OptIn(ExperimentalCoroutinesApi::class)
class DefaultDeckIndexTest : DefaultDeckTestBase() {
  private suspend fun TestScope.four(settings: DeckSettings = DeckSettings(autoPlay = false)) =
    loaded(settings, parts = Four)

  private fun TestScope.playingAt(
    rig: Rig,
    position: Duration,
  ) {
    rig.deck.play()
    settle(Timings.playStart)
    rig.player.moveTo(position)
    runCurrent()
  }

  private val Rig.counter: Duration
    get() = deck.state.value.counter

  private val Rig.indexed: List<DeckEvent.Index>
    get() = events.filterIsInstance<DeckEvent.Index>()

  @Test
  fun insert_atAVideoWithAutoPlayOff_staysStoppedAtItsMark() =
    runTest {
      val rig = loaded(DeckSettings(autoPlay = false), parts = Four, startAt = 2)

      assertEquals(Transport.Stopped, rig.transport)
      assertEquals(3.minutes, rig.counter)
      assertEquals(2, rig.deck.state.value.part)
      assertEquals(listOf(3.minutes), rig.player.seeks)
      assertTrue(rig.events.none { it is DeckEvent.PlayEngaged })
    }

  @Test
  fun insert_atAVideoWithAutoPlayOn_playsFromItsMarkAndNeverFromTheStartOfTheTape() =
    runTest {
      val rig = loaded(DeckSettings(autoPlay = true), parts = Four, startAt = 2)
      settle(Timings.playStart)

      assertEquals(Transport.Playing, rig.transport)
      assertEquals(listOf(3.minutes), rig.player.seeks)
      assertTrue(rig.events.any { it is DeckEvent.PlayEngaged })
      assertEquals(2, rig.deck.state.value.part)
    }

  @Test
  fun insert_atTheFirstVideo_seeksNowhere() =
    runTest {
      val rig = loaded(DeckSettings(autoPlay = false), parts = Four, startAt = 0)

      assertTrue(rig.player.seeks.isEmpty())
    }

  @Test
  fun insert_atAVideoThatIsNotOnTheTape_staysAtTheStart() =
    runTest {
      val rig = loaded(DeckSettings(autoPlay = false), parts = Four, startAt = 9)

      assertEquals(Duration.ZERO, rig.counter)
    }

  @Test
  fun state_afterInsert_knowsTheMarks() =
    runTest {
      val rig = four()

      assertEquals(Marks, rig.deck.state.value.marks)
      assertEquals(0, rig.deck.state.value.part)
    }

  @Test
  fun indexForward_inPlay_windsToTheNextMarkAndPlays() =
    runTest {
      val rig = four()
      playingAt(rig, 30.seconds)

      rig.deck.indexForward()
      runCurrent()

      assertEquals(Transport.FastForward, rig.transport)
      assertEquals(1, rig.deck.state.value.indexTarget)
      assertFalse(rig.player.state.value.playing)

      settle(Timings.fullWind)

      assertEquals(Transport.Playing, rig.transport)
      assertEquals(2.minutes, rig.player.seeks.last())
      assertNull(rig.deck.state.value.indexTarget)
      assertTrue(rig.player.state.value.playing)
    }

  @Test
  fun indexForward_endOfTheWind_emitsIndexAndNoWindOrEdgeEvent() =
    runTest {
      val rig = four()
      playingAt(rig, 30.seconds)
      rig.events.clear()

      rig.deck.indexForward()
      settle(Timings.fullWind)

      assertEquals(
        listOf(
          DeckEvent.WindStarted(Direction.Forward),
          DeckEvent.WindEnded,
          DeckEvent.Index(1, true),
          DeckEvent.PlayEngaged,
        ),
        rig.events,
      )
    }

  @Test
  fun indexForward_inPause_releasesTheTapeAndPlaysAtTheMark() =
    runTest {
      val rig = four()
      playingAt(rig, 30.seconds)
      rig.deck.pause()
      settle(Timings.resume)

      rig.deck.indexForward()
      runCurrent()
      assertEquals(Transport.FastForward, rig.transport)
      settle(Timings.fullWind)

      assertEquals(Transport.Playing, rig.transport)
      assertEquals(2.minutes, rig.player.seeks.last())
    }

  @Test
  fun indexForward_inCue_endsTheSearchAndPlaysAtTheMark() =
    runTest {
      val rig = four()
      playingAt(rig, 30.seconds)
      rig.deck.fastForward()
      settle(Timings.searchSettle)
      assertEquals(Transport.Cue, rig.transport)
      rig.events.clear()

      rig.deck.indexForward()
      settle(Timings.fullWind)

      assertEquals(
        listOf(
          DeckEvent.SearchEnded,
          DeckEvent.WindStarted(Direction.Forward),
          DeckEvent.WindEnded,
          DeckEvent.Index(1, true),
          DeckEvent.PlayEngaged,
        ),
        rig.events,
      )
      assertEquals(Transport.Playing, rig.transport)
    }

  @Test
  fun indexBack_inReview_endsTheSearchAndPlaysAtTheMark() =
    runTest {
      val rig = four()
      playingAt(rig, 2.minutes + 30.seconds)
      rig.deck.rewind()
      settle(Timings.searchSettle)
      assertEquals(Transport.Review, rig.transport)

      rig.deck.indexBack()
      settle(Timings.fullWind)

      assertEquals(Transport.Playing, rig.transport)
      assertEquals(2.minutes, rig.player.seeks.last())
      assertEquals(listOf(DeckEvent.Index(1, true)), rig.indexed)
    }

  @Test
  fun indexForward_fromStop_staysStoppedAtTheMark() =
    runTest {
      val rig = four()
      rig.events.clear()

      rig.deck.indexForward()
      settle(Timings.fullWind)

      assertEquals(Transport.Stopped, rig.transport)
      assertEquals(2.minutes, rig.counter)
      assertEquals(2.minutes, rig.player.seeks.last())
      assertFalse(rig.player.state.value.playing)
      assertEquals<List<DeckEvent>>(
        listOf(DeckEvent.WindStarted(Direction.Forward), DeckEvent.WindEnded, DeckEvent.Index(1, false)),
        rig.events,
      )
    }

  @Test
  fun indexBack_fromStopAfterTheStart_windsToTheStartOfTheVideo() =
    runTest {
      val rig = four(DeckSettings(autoPlay = false, autoRewind = false))
      rig.deck.fastForward()
      settle(Timings.fullWind * 2)
      assertEquals(TapeLength, rig.counter)

      rig.deck.indexBack()
      runCurrent()
      assertEquals(Transport.Rewind, rig.transport)
      settle(Timings.fullWind)

      assertEquals(8.minutes, rig.counter)
      assertEquals(3, rig.deck.state.value.part)
      assertEquals(Transport.Stopped, rig.transport)
    }

  @Test
  fun indexBack_withinThreeSecondsOfTheStart_goesToThePreviousVideo() =
    runTest {
      val rig = four()
      playingAt(rig, 3.minutes + 2.seconds)

      rig.deck.indexBack()
      settle(Timings.fullWind)

      assertEquals(listOf(DeckEvent.Index(1, true)), rig.indexed)
      assertEquals(2.minutes, rig.player.seeks.last())
    }

  @Test
  fun indexBack_beyondThreeSecondsOfTheStart_goesToTheStartOfThisVideo() =
    runTest {
      val rig = four()
      playingAt(rig, 3.minutes + 4.seconds)

      rig.deck.indexBack()
      settle(Timings.fullWind)

      assertEquals(listOf(DeckEvent.Index(2, true)), rig.indexed)
      assertEquals(3.minutes, rig.player.seeks.last())
      assertEquals(Transport.Playing, rig.transport)
    }

  @Test
  fun indexBack_inTheFirstVideo_doesNothing() =
    runTest {
      val rig = four()
      playingAt(rig, 30.seconds)

      rig.deck.indexBack()
      settle(Timings.fullWind)

      assertEquals(Transport.Playing, rig.transport)
      assertTrue(rig.indexed.isEmpty())
      assertNull(rig.deck.state.value.pending)
    }

  @Test
  fun indexForward_inTheLastVideo_doesNothing() =
    runTest {
      val rig = four()
      playingAt(rig, 9.minutes)

      rig.deck.indexForward()
      settle(Timings.fullWind)

      assertEquals(Transport.Playing, rig.transport)
      assertTrue(rig.indexed.isEmpty())
    }

  @Test
  fun index_onATapeOfOne_isDead() =
    runTest {
      val rig = loaded()
      playingAt(rig, 30.seconds)

      rig.deck.indexForward()
      rig.deck.indexBack()
      settle(Timings.fullWind)

      assertEquals(Transport.Playing, rig.transport)
      assertTrue(rig.indexed.isEmpty())
      assertTrue(rig.player.seeks.isEmpty())
    }

  @Test
  fun indexForward_duringAnIndexWind_movesTheTargetOneMoreMark() =
    runTest {
      val rig = four()
      rig.deck.indexForward()
      runCurrent()
      assertEquals(1, rig.deck.state.value.indexTarget)

      rig.deck.indexForward()
      runCurrent()
      assertEquals(2, rig.deck.state.value.indexTarget)
      settle(Timings.fullWind)

      assertEquals(3.minutes, rig.counter)
      assertEquals(listOf(DeckEvent.Index(2, false)), rig.indexed)
      assertEquals(Transport.Stopped, rig.transport)
    }

  @Test
  fun indexBack_duringAnIndexWind_movesTheTargetBackOneMark() =
    runTest {
      val rig = four()
      rig.deck.index(to = 3)
      runCurrent()
      rig.deck.indexBack()
      settle(Timings.fullWind)

      assertEquals(listOf(DeckEvent.Index(2, false)), rig.indexed)
      assertEquals(3.minutes, rig.counter)
    }

  @Test
  fun indexWind_toAMarkRightBeside_takesTheMinimumTravel() =
    runTest {
      val rig = four()
      playingAt(rig, 2.minutes - 1.seconds)

      rig.deck.indexForward()
      settle(Timings.indexWindMinimum - 100.milliseconds)
      assertEquals(Transport.FastForward, rig.transport)
      settle(200.milliseconds)

      assertEquals(Transport.Playing, rig.transport)
    }

  @Test
  fun indexWind_toAFarMark_takesTimeInProportionToTheDistance() =
    runTest {
      val rig = four()

      rig.deck.index(to = 3)
      settle(Timings.fullWind * 0.8 - 300.milliseconds)
      assertEquals(Transport.FastForward, rig.transport)
      settle(600.milliseconds)

      assertEquals(Transport.Stopped, rig.transport)
      assertEquals(8.minutes, rig.counter)
    }

  @Test
  fun index_toAVideo_windsToItsMark() =
    runTest {
      val rig = four()
      playingAt(rig, 30.seconds)

      rig.deck.index(to = 2)
      settle(Timings.fullWind)

      assertEquals(listOf(DeckEvent.Index(2, true)), rig.indexed)
      assertEquals(Transport.Playing, rig.transport)
      assertEquals(3.minutes, rig.player.seeks.last())
    }

  @Test
  fun index_toAVideoThatIsNotThere_doesNothing() =
    runTest {
      val rig = four()
      rig.events.clear()

      rig.deck.index(to = 4)
      settle(Timings.fullWind)

      assertEquals(Transport.Stopped, rig.transport)
      assertTrue(rig.events.isEmpty())
    }

  @Test
  fun stop_duringAnIndexWind_stopsWhereTheTapeIs() =
    runTest {
      val rig = four()
      rig.deck.index(to = 3)
      settle(1.seconds)
      rig.deck.stop()
      settle(Timings.stop)

      assertEquals(Transport.Stopped, rig.transport)
      assertTrue(rig.indexed.isEmpty())
      assertTrue(rig.events.contains(DeckEvent.Stopped))
      assertNull(rig.deck.state.value.indexTarget)
    }

  @Test
  fun part_inPlay_followsTheCounterAcrossAMark() =
    runTest {
      val rig = four()
      playingAt(rig, 1.minutes)
      assertEquals(0, rig.deck.state.value.part)

      rig.player.moveTo(2.minutes)
      runCurrent()
      assertEquals(1, rig.deck.state.value.part)

      rig.player.moveTo(8.minutes + 1.seconds)
      runCurrent()
      assertEquals(3, rig.deck.state.value.part)
    }

  @Test
  fun part_inSearchBothWays_followsTheCounter() =
    runTest {
      val rig = four()
      playingAt(rig, 1.minutes)
      rig.deck.fastForward()
      settle(Timings.searchSettle)
      rig.player.moveTo(2.minutes + 5.seconds)
      runCurrent()
      assertEquals(1, rig.deck.state.value.part)

      rig.deck.rewind()
      settle(Timings.searchSettle)
      rig.player.moveTo(1.minutes + 59.seconds)
      runCurrent()
      assertEquals(0, rig.deck.state.value.part)
    }

  @Test
  fun part_afterAWindToTheEnds_isThatOfTheNewCounter() =
    runTest {
      val rig = four(DeckSettings(autoPlay = false, autoRewind = false))

      rig.deck.fastForward()
      settle(Timings.fullWind * 2)
      assertEquals(3, rig.deck.state.value.part)

      rig.deck.rewind()
      settle(Timings.fullWind * 2)
      assertEquals(0, rig.deck.state.value.part)
    }

  @Test
  fun part_afterAFrameStepAcrossAMark_followsTheCounter() =
    runTest {
      val rig = four()
      playingAt(rig, 2.minutes - 40.milliseconds)
      rig.deck.pause()
      settle(Timings.resume)
      rig.deck.fastForward()
      rig.player.moveTo(2.minutes)
      settle(Timings.resume)

      assertEquals(1, rig.deck.state.value.part)
    }

  @Test
  fun indexBack_duringAutoRewindWithPlayQueued_stillPlaysAtTheMark() =
    runTest {
      val rig = four(DeckSettings(autoPlay = true, autoRewind = true))
      rig.player.emit(TapePlayerEvent.Ended(TapeLength))
      settle(Timings.stop + 1.seconds)
      assertEquals(Transport.Rewind, rig.transport)
      rig.deck.play()
      runCurrent()

      rig.deck.indexBack()
      settle(Timings.fullWind * 2)

      assertEquals(Transport.Playing, rig.transport)
      assertEquals(8.minutes, rig.player.seeks.last())
    }

  @Test
  fun indexBack_duringTheRewindBeforePlay_stillPlaysAtTheMark() =
    runTest {
      val rig = four(DeckSettings(autoPlay = false, autoRewind = false))
      rig.deck.fastForward()
      settle(Timings.fullWind * 2)
      rig.deck.play()
      runCurrent()
      assertEquals(Transport.Rewind, rig.transport)

      rig.deck.indexBack()
      settle(Timings.fullWind * 2)

      assertEquals(Transport.Playing, rig.transport)
      assertEquals(8.minutes, rig.player.seeks.last())
    }

  @Test
  fun insert_playerShorterThanTheParts_keepsOnlyTheMarksOnItsTape() =
    runTest {
      val rig = loaded(parts = Four, player = FakeTapePlayer(duration = 2.minutes + 30.seconds))
      assertEquals(listOf(Duration.ZERO, 2.minutes), rig.deck.state.value.marks)

      rig.deck.index(to = 2)
      rig.deck.indexBack()
      settle(Timings.fullWind)
      assertEquals(Transport.Stopped, rig.transport)
      assertEquals(Duration.ZERO, rig.counter)

      rig.deck.indexForward()
      settle(Timings.fullWind)
      rig.deck.indexForward()
      settle(Timings.fullWind)
      assertEquals(2.minutes, rig.counter)
      assertEquals(listOf(DeckEvent.Index(1, false)), rig.indexed)
    }

  @Test
  fun insert_playerOfUnknownDuration_keepsTheMarks() =
    runTest {
      val rig = loaded(parts = Four, player = FakeTapePlayer(duration = Duration.ZERO))

      assertEquals(Marks, rig.deck.state.value.marks)
    }

  @Test
  fun index_withNoMarks_doesNothing() =
    runTest {
      val rig = loaded(parts = emptyList())
      rig.events.clear()

      rig.deck.indexForward()
      rig.deck.indexBack()
      rig.deck.index(to = 0)
      settle(Timings.fullWind)

      assertTrue(
        rig.deck.state.value.marks
          .isEmpty(),
      )
      assertEquals(0, rig.deck.state.value.part)
      assertEquals(Transport.Stopped, rig.transport)
      assertTrue(rig.events.isEmpty())
    }

  @Test
  fun part_aTickUnderTheMark_isTheVideoOfTheMark() =
    runTest {
      val rig = four()
      playingAt(rig, 2.minutes - 1.milliseconds)
      assertEquals(1, rig.deck.state.value.part)

      rig.deck.indexForward()
      settle(Timings.fullWind)

      assertEquals(listOf(DeckEvent.Index(2, true)), rig.indexed)
    }

  @Test
  fun indexBack_atExactlyThreeSeconds_goesToTheStartOfThisVideo() =
    runTest {
      val rig = four()
      playingAt(rig, 3.minutes + 3.seconds)

      rig.deck.indexBack()
      settle(Timings.fullWind)

      assertEquals(listOf(DeckEvent.Index(2, true)), rig.indexed)
    }

  @Test
  fun indexBack_inPause_releasesAndPlaysAtTheMark() =
    runTest {
      val rig = four()
      playingAt(rig, 3.minutes + 10.seconds)
      rig.deck.pause()
      settle(Timings.resume)

      rig.deck.indexBack()
      settle(Timings.fullWind)

      assertEquals(Transport.Playing, rig.transport)
      assertEquals(listOf(DeckEvent.Index(2, true)), rig.indexed)
    }

  @Test
  fun play_duringAnIndexWind_playsWhereTheTapeIsAndStopsTheWhine() =
    runTest {
      val rig = four()
      rig.events.clear()
      rig.deck.index(to = 3)
      settle(1.seconds)

      rig.deck.play()
      settle(Timings.stop + Timings.playStart)

      assertEquals(Transport.Playing, rig.transport)
      assertTrue(rig.indexed.isEmpty())
      assertEquals(1, rig.events.count { it is DeckEvent.WindStarted })
      assertEquals(1, rig.events.count { it == DeckEvent.WindEnded })
    }

  @Test
  fun eject_duringAnIndexWind_stopsTheWhineAndRewindsTheTape() =
    runTest {
      val rig = four()
      rig.deck.index(to = 3)
      settle(2.seconds)

      val ejecting = async { rig.deck.eject() }
      settle(Timings.fullWind)
      ejecting.await()

      assertEquals(Transport.Empty, rig.transport)
      assertEquals(Duration.ZERO, rig.player.seeks.last())
      assertEquals(rig.events.count { it is DeckEvent.WindStarted }, rig.events.count { it == DeckEvent.WindEnded })
      assertTrue(rig.events.contains(DeckEvent.Ejected))
      assertTrue(rig.indexed.isEmpty())
    }

  @Test
  fun indexBack_reversingAWind_keepsTheCounterAndWhinesTheOtherWay() =
    runTest {
      val rig = four()
      rig.events.clear()
      rig.deck.index(to = 3)
      settle(3.seconds)
      val before = rig.counter
      assertTrue(before > 3.minutes)

      repeat(3) {
        rig.deck.indexBack()
        runCurrent()
      }

      assertEquals(Transport.Rewind, rig.transport)
      assertEquals(0, rig.deck.state.value.indexTarget)
      assertTrue((rig.counter - before).absoluteValue < 1.seconds)
      settle(Timings.fullWind)

      assertEquals(Duration.ZERO, rig.counter)
      assertEquals(listOf(DeckEvent.Index(0, false)), rig.indexed)
      assertEquals(
        listOf(DeckEvent.WindStarted(Direction.Forward), DeckEvent.WindStarted(Direction.Backward)),
        rig.events.filterIsInstance<DeckEvent.WindStarted>(),
      )
      assertEquals(1, rig.events.count { it == DeckEvent.WindEnded })
    }

  @Test
  fun index_pressedPastTheLastAndFirstMark_stopsAtThem() =
    runTest {
      val rig = four()

      repeat(6) {
        rig.deck.indexForward()
        runCurrent()
      }
      assertEquals(3, rig.deck.state.value.indexTarget)
      settle(Timings.fullWind)
      assertEquals(8.minutes, rig.counter)

      repeat(6) {
        rig.deck.indexBack()
        runCurrent()
      }
      settle(Timings.fullWind)
      assertEquals(Duration.ZERO, rig.counter)
      assertEquals(listOf(3, 0), rig.indexed.map { it.part })
    }

  @Test
  fun tapeEdgeEvents_duringAnIndexWind_areIgnored() =
    runTest {
      val rig = four()
      rig.deck.index(to = 3)
      runCurrent()

      rig.player.emit(TapePlayerEvent.Ended(TapeLength))
      rig.player.emit(TapePlayerEvent.ShuttleReachedEdge(TapeEdge.End, TapeLength))
      runCurrent()
      assertEquals(Transport.FastForward, rig.transport)
      settle(Timings.fullWind)

      assertEquals(listOf(DeckEvent.Index(3, false)), rig.indexed)
      assertFalse(rig.events.contains(DeckEvent.TapeEnd))
    }
}
