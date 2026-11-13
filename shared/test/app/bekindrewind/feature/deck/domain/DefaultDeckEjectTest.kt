package app.bekindrewind.feature.deck.domain

import app.bekindrewind.core.domain.deck.DeckEvent
import app.bekindrewind.core.domain.deck.DeckSettings
import app.bekindrewind.core.domain.deck.Transport
import app.bekindrewind.core.domain.look.VhsLook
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

private val EjectTotal = 1350.milliseconds

@OptIn(ExperimentalCoroutinesApi::class)
class DefaultDeckEjectTest : DefaultDeckTestBase() {
  private suspend fun TestScope.ejectTakes1350From(prepare: (Rig) -> Unit) {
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
  fun eject_fromPaused_takes1350() = runTest { ejectTakes1350From { it.deck.pause() } }

  @Test
  fun eject_fromCue_takes1350() = runTest { ejectTakes1350From { it.deck.fastForward() } }

  @Test
  fun eject_fromReview_takes1350() = runTest { ejectTakes1350From { it.deck.rewind() } }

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
      val inserting = async { rig.deck.insert(Video, VhsLook()) }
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
      val inserting = async { rig.deck.insert(Video, VhsLook()) }
      settle()

      assertNull(inserting.await())
      assertEquals(Transport.Playing, rig.transport)
    }
}
