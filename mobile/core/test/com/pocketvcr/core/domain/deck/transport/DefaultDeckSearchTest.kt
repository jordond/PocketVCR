package com.pocketvcr.core.domain.deck.transport

import com.pocketvcr.core.model.deck.DeckSettings
import com.pocketvcr.core.model.deck.Transport
import com.pocketvcr.core.platform.media.TapeEdge
import com.pocketvcr.core.platform.media.TapePlayerEvent
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

class DefaultDeckSearchTest : DefaultDeckTestBase() {
  @Test
  fun holdSearch_inReview_runsFasterBackwardsUntilLetGo() =
    runTest {
      val rig = loaded(DeckSettings(autoPlay = true))
      rig.deck.rewind()
      settle()

      rig.deck.holdSearch(true)
      settle()
      assertEquals(-Timings.heldSearchRate, rig.player.state.value.shuttleRate)

      rig.deck.holdSearch(false)
      settle()
      assertEquals(-Timings.searchRate, rig.player.state.value.shuttleRate)
      assertEquals(Transport.Review, rig.transport)
    }

  @Test
  fun holdSearch_sentWithTheButtonThatStartsTheSearch_isKeptUntilTheSearchHasSettled() =
    runTest {
      val rig = loaded(DeckSettings(autoPlay = true))

      rig.deck.fastForward()
      rig.deck.holdSearch(true)
      runCurrent()
      assertEquals(Timings.searchRate, rig.player.state.value.shuttleRate)

      settle(Timings.searchSettle)
      assertEquals(Transport.Cue, rig.transport)
      assertEquals(Timings.heldSearchRate, rig.player.state.value.shuttleRate)
    }

  @Test
  fun holdSearch_arrivingWhileTheSearchSettles_isCarriedOutAfterIt() =
    runTest {
      val rig = loaded(DeckSettings(autoPlay = true))
      rig.deck.rewind()
      runCurrent()

      advanceTimeBy(Timings.searchSettle / 2)
      rig.deck.holdSearch(true)
      settle(Timings.searchSettle)

      assertEquals(-Timings.heldSearchRate, rig.player.state.value.shuttleRate)
    }

  @Test
  fun holdSearch_sentBehindAButtonWhileTheDeckIsBusy_followsThatButton() =
    runTest {
      val rig = loaded(DeckSettings(autoPlay = true))
      rig.deck.fastForward()
      runCurrent()

      rig.deck.rewind()
      rig.deck.holdSearch(true)
      settle(Timings.searchSettle * 2)

      assertEquals(Transport.Review, rig.transport)
      assertEquals(-Timings.heldSearchRate, rig.player.state.value.shuttleRate)
    }

  @Test
  fun holdSearch_sentBeforeTheLastButton_isDroppedWithTheButtonItFollowed() =
    runTest {
      val rig = loaded(DeckSettings(autoPlay = true))
      rig.deck.fastForward()
      runCurrent()

      rig.deck.holdSearch(true)
      rig.deck.rewind()
      settle(Timings.searchSettle * 2)

      assertEquals(Transport.Review, rig.transport)
      assertEquals(-Timings.searchRate, rig.player.state.value.shuttleRate)
    }

  @Test
  fun releaseSearch_sentWithTheButtonAndItsHold_endsTheSearchOnceItHasBegun() =
    runTest {
      val rig = loaded(DeckSettings(autoPlay = true))

      rig.deck.fastForward()
      rig.deck.holdSearch(true)
      rig.deck.releaseSearch()
      settle(Timings.searchSettle * 2)

      assertEquals(Transport.Playing, rig.transport)
      assertEquals(null, rig.deck.state.value.searchRate)
    }

  @Test
  fun releaseSearch_inCue_returnsToPlay() =
    runTest {
      val rig = loaded(DeckSettings(autoPlay = true))
      rig.deck.fastForward()
      settle()

      rig.deck.releaseSearch()
      settle()

      assertEquals(Transport.Playing, rig.transport)
      assertNull(rig.deck.state.value.searchRate)
      assertTrue(rig.player.state.value.playing)
    }

  @Test
  fun reviewIntoTheStart_seeksThereSoAPlayAfterItPlays() =
    runTest {
      val rig = loaded(DeckSettings(autoPlay = true))
      rig.player.moveTo(5.seconds)
      rig.deck.rewind()
      settle()

      rig.player.moveTo(Duration.ZERO)
      rig.player.emit(TapePlayerEvent.ShuttleReachedEdge(TapeEdge.Start, Duration.ZERO))
      settle()
      assertEquals(Transport.Stopped, rig.transport)
      assertEquals(Duration.ZERO, rig.player.seeks.last())

      rig.deck.play()
      settle()
      assertEquals(Transport.Playing, rig.transport)
      assertTrue(rig.player.state.value.playing)
    }
}
