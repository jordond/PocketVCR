package app.bekindrewind.feature.deck.domain

import app.bekindrewind.core.domain.deck.DeckButton
import app.bekindrewind.core.domain.deck.DeckEvent
import app.bekindrewind.core.domain.deck.DeckSettings
import app.bekindrewind.core.domain.deck.DeckTimings
import app.bekindrewind.core.domain.deck.Direction
import app.bekindrewind.core.domain.deck.Transport
import app.bekindrewind.core.domain.look.VhsLook
import app.bekindrewind.core.domain.tape.VideoRef
import app.bekindrewind.core.platform.media.FakeTapePlayer
import app.bekindrewind.core.platform.media.MediaError
import app.bekindrewind.core.platform.media.TapeEdge
import app.bekindrewind.core.platform.media.TapePlayerEvent
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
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
}
