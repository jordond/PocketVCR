package app.bekindrewind.feature.deck.ui

import app.bekindrewind.core.domain.deck.DeckButton
import app.bekindrewind.core.domain.deck.DeckPhase
import app.bekindrewind.core.domain.deck.MechanismStep
import app.bekindrewind.core.domain.deck.Transport
import app.bekindrewind.core.domain.tape.VideoRef
import app.bekindrewind.core.platform.media.BlankImageBitmap
import app.bekindrewind.core.platform.media.MediaError
import app.bekindrewind.core.platform.media.ProbeOutcome
import app.bekindrewind.ui.components.takeover.TakeoverStage
import app.bekindrewind.ui.navigation.PlayerEntry
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

private val Phase = { step: MechanismStep -> DeckPhase(step, 500.milliseconds) }

@OptIn(ExperimentalCoroutinesApi::class)
class PlayerModelTakeoverTest : PlayerModelTestBase() {
  private fun TestScope.phase(
    transport: Transport,
    step: MechanismStep?,
  ) {
    deck.become(transport, phase = step?.let(Phase))
    runCurrent()
  }

  @Test
  fun insert_newTape_showsConvertingAndInsertsOnlyAfterTheConversion() =
    test {
      val model = model(entry = PlayerEntry.NewTape)

      assertEquals(TakeoverStage.Converting, model.state.value.takeover)
      advanceTimeBy(TakeoverStage.Converting.length - Tick)
      runCurrent()
      assertTrue(deck.inserted.isEmpty())
      assertEquals(TakeoverStage.Converting, model.state.value.takeover)

      advanceTimeBy(Tick)
      runCurrent()
      assertEquals(listOf<VideoRef>(Video), deck.inserted)
    }

  @Test
  fun insert_newTape_handsOverToTheDeckPhaseAfterTheConversion() =
    test {
      val model = model(entry = PlayerEntry.NewTape)
      advanceTimeBy(TakeoverStage.Converting.length)
      runCurrent()

      phase(Transport.Loading, MechanismStep.Seating)

      assertEquals(TakeoverStage.Seating, model.state.value.takeover)
    }

  @Test
  fun insert_newTape_loadsTheSleevePictureForTheConversion() =
    test {
      val picture = BlankImageBitmap()
      labels.picture = picture

      val model = model(entry = PlayerEntry.NewTape)

      assertSame(picture, model.state.value.picture)
    }

  @Test
  fun insert_tapeFromTheShelf_insertsAtOnceWithoutConverting() =
    test {
      val model = model()

      assertEquals(listOf<VideoRef>(Video), deck.inserted)
      assertNull(model.state.value.takeover)
    }

  @Test
  fun begin_tapeFromTheShelf_coversTheFirstFrameWithSeatingBeforeAnythingLoads() =
    test {
      val model = newModel()

      model.begin(PlayerEntry.FromShelf)

      assertEquals(TakeoverStage.Seating, model.state.value.takeover)
      assertNotNull(model.state.value.takeoverStartedAt)
      assertTrue(deck.inserted.isEmpty())
    }

  @Test
  fun begin_newTape_coversTheFirstFrameWithConverting() =
    test {
      val model = newModel()

      model.begin(PlayerEntry.NewTape)

      assertEquals(TakeoverStage.Converting, model.state.value.takeover)
    }

  @Test
  fun insert_tapeFromTheShelf_staysCoveredUntilTheLoadHasRun() =
    test {
      val model = newModel()

      model.insert(repository.add(Video, TapeLength).id)

      assertEquals(TakeoverStage.Seating, model.state.value.takeover)
      assertTrue(deck.inserted.isEmpty())
    }

  @Test
  fun takeoverStartedAt_aNewStep_movesAndTheSameStepKeepsIt() =
    test {
      val model = model()
      phase(Transport.Loading, MechanismStep.Seating)
      val seating = model.state.value.takeoverStartedAt
      clock += 100.milliseconds
      deck.update { it.copy(counter = 1.seconds) }
      runCurrent()
      assertEquals(seating, model.state.value.takeoverStartedAt)

      phase(Transport.Loading, MechanismStep.Threading)

      assertNotEquals(seating, model.state.value.takeoverStartedAt)
    }

  @Test
  fun takeoverStartedAt_whenTheDeckEmptiesWhileLeaving_keepsTheEjectStart() =
    test {
      val model = model()
      phase(Transport.Ejecting, MechanismStep.Unseating)
      model.eject()
      runCurrent()
      val started = model.state.value.takeoverStartedAt
      clock += 100.milliseconds

      phase(Transport.Empty, null)

      assertEquals(started, model.state.value.takeoverStartedAt)
    }

  @Test
  fun eject_whileConverting_neverInsertsAndStaysCovered() =
    test {
      val model = model(entry = PlayerEntry.NewTape)

      model.eject()
      advanceTimeBy(TakeoverStage.Converting.length * 2)
      runCurrent()

      assertTrue(deck.inserted.isEmpty())
      assertTrue(player.closed)
      assertEquals(TakeoverStage.Converting, model.state.value.takeover)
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
      assertEquals(TakeoverStage.Threading, model.state.value.takeover)
    }

  @Test
  fun takeover_whileTheDeckLoads_followsItsPhaseAndThenClears() =
    test {
      val model = model()

      phase(Transport.Loading, MechanismStep.Seating)
      assertEquals(TakeoverStage.Seating, model.state.value.takeover)
      phase(Transport.Loading, MechanismStep.Threading)
      assertEquals(TakeoverStage.Threading, model.state.value.takeover)
      phase(Transport.Stopped, null)
      assertNull(model.state.value.takeover)
    }

  @Test
  fun skipTakeover_whileLoading_hidesItUntilLoaded() =
    test {
      val model = model()
      phase(Transport.Loading, MechanismStep.Seating)

      model.skipTakeover()
      assertNull(model.state.value.takeover)
      phase(Transport.Loading, MechanismStep.Threading)

      assertNull(model.state.value.takeover)
      assertEquals(
        MechanismStep.Threading,
        model.state.value.phase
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

      assertEquals(TakeoverStage.Unthreading, model.state.value.takeover)
    }

  @Test
  fun skipTakeover_whileConverting_isIgnored() =
    test {
      val model = model(entry = PlayerEntry.NewTape)

      model.skipTakeover()
      assertEquals(TakeoverStage.Converting, model.state.value.takeover)
      advanceTimeBy(TakeoverStage.Converting.length)
      runCurrent()
      phase(Transport.Loading, MechanismStep.Seating)

      assertEquals(TakeoverStage.Seating, model.state.value.takeover)
    }

  @Test
  fun skipTakeover_duringEject_isIgnored() =
    test {
      val model = model()
      phase(Transport.Ejecting, MechanismStep.Unthreading)

      model.skipTakeover()

      assertEquals(TakeoverStage.Unthreading, model.state.value.takeover)
    }

  @Test
  fun takeover_whenTheLoadFails_isClearedSoTheDialogShows() =
    test {
      prober.outcome = ProbeOutcome.Unplayable(MediaError.Unsupported)

      val model = model(entry = PlayerEntry.NewTape)
      advanceTimeBy(TakeoverStage.Converting.length)
      runCurrent()

      assertTrue(model.state.value.failed)
      assertNull(model.state.value.takeover)
    }

  @Test
  fun takeover_whenTheDeckCannotLoad_isCleared() =
    test {
      deck.insertError = MediaError.Unreadable
      val model = model()

      phase(Transport.Loading, MechanismStep.Seating)

      assertNull(model.state.value.takeover)
    }

  @Test
  fun eject_followsTheDeckThroughUnthreadingAndUnseating() =
    test {
      val model = model()
      phase(Transport.Stopped, null)

      model.eject()
      runCurrent()
      phase(Transport.Ejecting, MechanismStep.Unthreading)
      assertEquals(TakeoverStage.Unthreading, model.state.value.takeover)
      phase(Transport.Ejecting, MechanismStep.Unseating)
      assertEquals(TakeoverStage.Unseating, model.state.value.takeover)
      phase(Transport.Empty, null)
      assertEquals(TakeoverStage.Unseating, model.state.value.takeover)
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
