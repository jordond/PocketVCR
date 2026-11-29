package com.pocketvcr.feature.player.ui

import com.pocketvcr.core.data.tape.addVideo
import com.pocketvcr.core.model.deck.DeckButton
import com.pocketvcr.core.model.deck.DeckPhase
import com.pocketvcr.core.model.deck.MechanismStep
import com.pocketvcr.core.model.deck.Transport
import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.media.ProbeOutcome
import com.pocketvcr.ui.takeover.TakeoverStage
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

private val Phase = { step: MechanismStep -> DeckPhase(step, 500.milliseconds) }

class PlayerModelTakeoverTest : PlayerModelTestBase() {
  private fun TestScope.phase(
    transport: Transport,
    step: MechanismStep?,
  ) {
    deck.become(transport, phase = step?.let(Phase))
    runCurrent()
  }

  @Test
  fun insert_followsTheDeckPhaseFromSeating() =
    test {
      val model = model()

      phase(Transport.Loading, MechanismStep.Seating)

      assertEquals(TakeoverStage.Seating, model.state.value.load.takeover)
    }

  @Test
  fun insert_tapeFromTheShelf_insertsAtOnce() =
    test {
      val model = model()

      assertEquals(listOf<VideoRef>(TapeVideo), deck.inserted)
      assertNull(model.state.value.load.takeover)
    }

  @Test
  fun init_coversTheFirstFrameWithSeatingBeforeAnythingLoads() =
    test {
      val model = newModel(NoTape)

      assertEquals(TakeoverStage.Seating, model.state.value.load.takeover)
      assertNotNull(model.state.value.load.takeoverStartedAt)
      assertTrue(deck.inserted.isEmpty())
    }

  @Test
  fun insert_tapeFromTheShelf_staysCoveredUntilTheLoadHasRun() =
    test {
      val model = newModel(repository.addVideo(TapeVideo, TapeLength).id)

      assertEquals(TakeoverStage.Seating, model.state.value.load.takeover)
      assertTrue(deck.inserted.isEmpty())
    }

  @Test
  fun takeoverStartedAt_aNewStep_movesAndTheSameStepKeepsIt() =
    test {
      val model = model()
      phase(Transport.Loading, MechanismStep.Seating)
      val seating = model.state.value.load.takeoverStartedAt
      clock += 100.milliseconds
      deck.update { it.copy(counter = 1.seconds) }
      runCurrent()
      assertEquals(seating, model.state.value.load.takeoverStartedAt)

      phase(Transport.Loading, MechanismStep.Threading)

      assertNotEquals(seating, model.state.value.load.takeoverStartedAt)
    }

  @Test
  fun takeoverStartedAt_whenTheDeckEmptiesWhileLeaving_keepsTheEjectStart() =
    test {
      val model = model()
      phase(Transport.Ejecting, MechanismStep.Unseating)
      model.eject()
      runCurrent()
      val started = model.state.value.load.takeoverStartedAt
      clock += 100.milliseconds

      phase(Transport.Empty, null)

      assertEquals(started, model.state.value.load.takeoverStartedAt)
    }

  @Test
  fun eject_beforeTheLoadHasRun_neverInsertsAndStaysCovered() =
    test {
      val model = newModel(repository.addVideo(TapeVideo, TapeLength).id)

      model.eject()
      runCurrent()

      assertTrue(deck.inserted.isEmpty())
      assertTrue(player.closed)
      assertEquals(TakeoverStage.Seating, model.state.value.load.takeover)
    }

  @Test
  fun back_duringTheLoad_ejectsAndKeepsTheStepOnShow() =
    test {
      val model = model()
      phase(Transport.Loading, MechanismStep.Threading)

      model.back()
      runCurrent()

      assertEquals(listOf(DeckButton.Eject), pressed)
      assertEquals(listOf<PlayerModel.Event>(PlayerModel.Event.Ejected), model.events.value.toList())
      assertEquals(TakeoverStage.Threading, model.state.value.load.takeover)
    }

  @Test
  fun takeover_whileTheDeckLoads_followsItsPhaseAndThenClears() =
    test {
      val model = model()

      phase(Transport.Loading, MechanismStep.Seating)
      assertEquals(TakeoverStage.Seating, model.state.value.load.takeover)
      phase(Transport.Loading, MechanismStep.Threading)
      assertEquals(TakeoverStage.Threading, model.state.value.load.takeover)
      phase(Transport.Stopped, null)
      assertNull(model.state.value.load.takeover)
    }

  @Test
  fun tubeSwitched_eachWay_isHeardThroughTheDecksFeedback() =
    test {
      val model = model()

      model.tubeSwitched(on = true)
      model.tubeSwitched(on = false)

      assertEquals(listOf(true, false), feedback.tube)
    }

  @Test
  fun skipTakeover_whileLoading_hidesItUntilLoaded() =
    test {
      val model = model()
      phase(Transport.Loading, MechanismStep.Seating)

      model.skipTakeover()
      assertNull(model.state.value.load.takeover)
      phase(Transport.Loading, MechanismStep.Threading)

      assertNull(model.state.value.load.takeover)
      assertEquals(
        MechanismStep.Threading,
        model.state.value.deck.phase
          ?.step,
      )
    }

  @Test
  fun skipTakeover_afterTheLoad_leavesTheEjectVisible() =
    test {
      val model = model()
      phase(Transport.Loading, MechanismStep.Seating)
      model.skipTakeover()
      phase(Transport.Stopped, null)

      phase(Transport.Ejecting, MechanismStep.Unthreading)

      assertEquals(TakeoverStage.Unthreading, model.state.value.load.takeover)
    }

  @Test
  fun skipTakeover_duringEject_isIgnored() =
    test {
      val model = model()
      phase(Transport.Ejecting, MechanismStep.Unthreading)

      model.skipTakeover()

      assertEquals(TakeoverStage.Unthreading, model.state.value.load.takeover)
    }

  @Test
  fun takeover_whenTheLoadFails_isClearedSoTheDialogShows() =
    test {
      prober.outcome = ProbeOutcome.Unplayable(MediaError.Unsupported)

      val model = model()

      assertTrue(model.state.value.load.failed)
      assertNull(model.state.value.load.takeover)
    }

  @Test
  fun takeover_whenTheDeckCannotLoad_isCleared() =
    test {
      deck.insertError = MediaError.Unreadable
      val model = model()

      phase(Transport.Loading, MechanismStep.Seating)

      assertNull(model.state.value.load.takeover)
    }

  @Test
  fun eject_followsTheDeckThroughUnthreadingAndUnseating() =
    test {
      val model = model()
      phase(Transport.Stopped, null)

      model.eject()
      runCurrent()
      phase(Transport.Ejecting, MechanismStep.Unthreading)
      assertEquals(TakeoverStage.Unthreading, model.state.value.load.takeover)
      phase(Transport.Ejecting, MechanismStep.Unseating)
      assertEquals(TakeoverStage.Unseating, model.state.value.load.takeover)
      phase(Transport.Empty, null)
      assertEquals(TakeoverStage.Unseating, model.state.value.load.takeover)
    }

  @Test
  fun takeoverStage_everyMechanismStep_mapsOneToOne() {
    val mapped = MechanismStep.entries.map { it.takeoverStage() }

    assertEquals(
      listOf(
        TakeoverStage.Seating,
        TakeoverStage.Threading,
        TakeoverStage.Unthreading,
        TakeoverStage.Unseating,
      ),
      mapped,
    )
    assertEquals(MechanismStep.entries.size, mapped.toSet().size)
  }
}
