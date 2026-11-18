package com.pocketvcr.feature.deck.domain

import com.pocketvcr.core.domain.deck.DeckEvent
import com.pocketvcr.core.domain.deck.DeckSettings
import com.pocketvcr.core.domain.deck.DeckTimings
import com.pocketvcr.core.domain.deck.Transport
import com.pocketvcr.core.domain.look.VhsLook
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.milliseconds

private val EjectTotal = DeckTimings().run { ejectUnthread + ejectUnseat }

@OptIn(ExperimentalCoroutinesApi::class)
class DefaultDeckEjectTest : DefaultDeckTestBase() {
  private suspend fun TestScope.ejectTakesItsTwoPhasesFrom(prepare: (Rig) -> Unit) {
    val rig = loaded(DeckSettings(autoPlay = true))
    settle()
    prepare(rig)
    settle()
    val ejecting = async { rig.deck.eject() }
    runCurrent()
    advanceTimeBy(EjectTotal - 1.milliseconds)
    assertEquals(Transport.Ejecting, rig.transport)
    advanceTimeBy(1.milliseconds)
    runCurrent()
    ejecting.await()
    assertEquals(Transport.Empty, rig.transport)
  }

  @Test
  fun eject_fromPaused_takesItsTwoPhases() = runTest { ejectTakesItsTwoPhasesFrom { it.deck.pause() } }

  @Test
  fun eject_fromCue_takesItsTwoPhases() = runTest { ejectTakesItsTwoPhasesFrom { it.deck.fastForward() } }

  @Test
  fun eject_fromReview_takesItsTwoPhases() = runTest { ejectTakesItsTwoPhasesFrom { it.deck.rewind() } }

  @Test
  fun eject_midTape_rewindsFirstWithoutATapeStartClunk() =
    runTest {
      val rig = loaded(DeckSettings(autoPlay = true))
      settle()
      rig.player.moveTo(TapeLength / 2)
      settle()

      val ejecting = async { rig.deck.eject() }
      settle(Timings.ejectRewind + Timings.ejectUnthread + Timings.ejectUnseat)
      ejecting.await()

      assertContains(rig.events, DeckEvent.WindEnded)
      assertFalse(DeckEvent.TapeStart in rig.events)
    }

  @Test
  fun eject_queuedBehindTheLoad_doesNotStartPlay() =
    runTest {
      val rig = Rig(this, DeckSettings(autoPlay = true))
      val inserting = async { rig.deck.insert(OneVideo, Frame, VhsLook()) }
      runCurrent()
      val ejecting = async { rig.deck.eject() }
      settle()

      assertNull(inserting.await())
      ejecting.await()
      assertFalse(DeckEvent.PlayEngaged in rig.events)
      assertFalse(rig.player.state.value.playing)
      assertEquals(Transport.Empty, rig.transport)
    }

  @Test
  fun insert_withAutoPlayAndNoEject_startsPlay() =
    runTest {
      val rig = Rig(this, DeckSettings(autoPlay = true))
      val inserting = async { rig.deck.insert(OneVideo, Frame, VhsLook()) }
      settle()

      assertNull(inserting.await())
      assertEquals(Transport.Playing, rig.transport)
    }
}
