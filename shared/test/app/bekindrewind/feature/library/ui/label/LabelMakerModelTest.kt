package app.bekindrewind.feature.library.ui.label

import app.bekindrewind.core.domain.tape.FakeTapeRepository
import app.bekindrewind.core.domain.tape.Sleeve
import app.bekindrewind.core.domain.tape.Tape
import app.bekindrewind.core.domain.tape.VideoRef
import app.bekindrewind.feature.library.ui.label.LabelMakerModel.Event
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

@OptIn(ExperimentalCoroutinesApi::class)
class LabelMakerModelTest {
  private val dispatcher = StandardTestDispatcher()
  private val repository = FakeTapeRepository()

  @BeforeTest
  fun setUp() = Dispatchers.setMain(dispatcher)

  @AfterTest
  fun tearDown() = Dispatchers.resetMain()

  private fun test(body: suspend TestScope.() -> Unit) = runTest(dispatcher) { body() }

  private suspend fun tape(name: String? = null): Tape {
    val tape = repository.add(VideoRef.Kept("kept-${repository.current.size}"), 7.minutes)
    if (name != null) repository.rename(tape.id, name)
    return repository.current.first { it.id == tape.id }
  }

  private fun TestScope.model(tape: Tape): LabelMakerModel =
    LabelMakerModel(repository).also {
      it.open(tape.id)
      runCurrent()
    }

  private fun TestScope.eventsOf(model: LabelMakerModel): List<Event> {
    val events = mutableListOf<Event>()
    backgroundScope.launch { model.events.collect { events += it } }
    return events
  }

  private fun storedName(tape: Tape) = repository.current.first { it.id == tape.id }.name

  private fun storedSleeve(tape: Tape) = repository.current.first { it.id == tape.id }.sleeve

  private fun Tape.otherSleeve() = Sleeve.entries.first { it != sleeve }

  @Test
  fun name_unchanged_cannotBeSaved() =
    test {
      val model = model(tape("Beach"))

      assertFalse(model.state.value.changed)

      model.setName("Beach day")
      assertTrue(model.state.value.changed)

      model.setName("Beach")
      assertFalse(model.state.value.changed)
    }

  @Test
  fun save_blankName_goesBackToTheDate() =
    test {
      val tape = tape("Beach")
      val model = model(tape)

      model.setName("   ")
      model.save()
      runCurrent()

      assertNull(storedName(tape))
    }

  @Test
  fun name_longerThanFortyCharacters_isCut() =
    test {
      val model = model(tape())

      model.setName("x".repeat(60))

      assertEquals("x".repeat(40), model.state.value.name)
    }

  @Test
  fun save_thatFails_keepsTheScreenOpen() =
    test {
      val tape = tape()
      val model = model(tape)
      val events = eventsOf(model)
      repository.relabelFailure = IllegalStateException("disk full")

      model.setName("Beach")
      model.save()
      runCurrent()

      assertEquals(listOf<Event>(Event.Failed), events)
      assertEquals("Beach", model.state.value.name)
      assertFalse(model.state.value.saving)
      assertNull(storedName(tape))
    }

  @Test
  fun useTheDate_clearsTheName() =
    test {
      val tape = tape("Beach")
      val model = model(tape)
      val events = eventsOf(model)

      model.useTheDate()
      runCurrent()

      assertNull(storedName(tape))
      assertEquals(listOf<Event>(Event.Saved), events)
    }

  @Test
  fun tapeThatIsGone_closesTheScreen() =
    test {
      val tape = tape("Beach")
      val model = model(tape)
      val events = eventsOf(model)

      repository.remove(tape.id)
      runCurrent()

      assertEquals(listOf<Event>(Event.Close), events)
    }

  @Test
  fun save_newName_renamesAndCloses() =
    test {
      val tape = tape()
      val model = model(tape)
      val events = eventsOf(model)

      model.setName("  Beach day ")
      model.save()
      runCurrent()

      assertEquals("Beach day", storedName(tape))
      assertEquals(listOf<Event>(Event.Saved), events)
    }

  @Test
  fun sleeve_changed_canBeSaved() =
    test {
      val tape = tape("Beach")
      val model = model(tape)

      model.setSleeve(tape.otherSleeve())
      assertTrue(model.state.value.changed)

      model.setSleeve(tape.sleeve)
      assertFalse(model.state.value.changed)
    }

  @Test
  fun save_nameAndSleeve_writesBoth() =
    test {
      val tape = tape()
      val model = model(tape)
      val events = eventsOf(model)
      val sleeve = tape.otherSleeve()

      model.setName("Beach day")
      model.setSleeve(sleeve)
      model.save()
      runCurrent()

      assertEquals("Beach day", storedName(tape))
      assertEquals(sleeve, storedSleeve(tape))
      assertEquals(listOf<Event>(Event.Saved), events)
    }

  @Test
  fun save_nothingChanged_writesNothing() =
    test {
      val tape = tape("Beach")
      val model = model(tape)
      val events = eventsOf(model)

      model.save()
      runCurrent()

      assertEquals("Beach", storedName(tape))
      assertEquals(tape.sleeve, storedSleeve(tape))
      assertTrue(events.isEmpty())
    }

  @Test
  fun useTheDate_afterColourChange_keepsTheColour() =
    test {
      val tape = tape("Beach")
      val model = model(tape)
      val sleeve = tape.otherSleeve()

      model.setSleeve(sleeve)
      model.useTheDate()
      runCurrent()

      assertNull(storedName(tape))
      assertEquals(sleeve, storedSleeve(tape))
    }

  @Test
  fun save_thatFailsWithNewColour_keepsTheColourOnTheScreen() =
    test {
      val tape = tape()
      val model = model(tape)
      val events = eventsOf(model)
      val sleeve = tape.otherSleeve()
      repository.relabelFailure = IllegalStateException("disk full")

      model.setSleeve(sleeve)
      model.save()
      runCurrent()

      assertEquals(listOf<Event>(Event.Failed), events)
      assertEquals(sleeve, model.state.value.sleeve)
      assertEquals(tape.sleeve, storedSleeve(tape))
    }
}
