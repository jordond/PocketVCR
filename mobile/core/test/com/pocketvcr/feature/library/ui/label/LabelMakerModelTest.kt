package com.pocketvcr.feature.library.ui.label

import com.pocketvcr.core.domain.analytics.NoAnalytics
import com.pocketvcr.core.domain.membership.FakeMembershipRepository
import com.pocketvcr.core.domain.membership.Standing
import com.pocketvcr.core.domain.store.DisplayPrice
import com.pocketvcr.core.domain.store.Ownership
import com.pocketvcr.core.domain.store.Pack
import com.pocketvcr.core.domain.store.StoreItem
import com.pocketvcr.core.domain.tape.FakeTapeRepository
import com.pocketvcr.core.domain.tape.LabelSource
import com.pocketvcr.core.domain.tape.LabelSticker
import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.core.domain.tape.Sleeve
import com.pocketvcr.core.domain.tape.SleeveStyle
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.domain.tape.addVideo
import com.pocketvcr.core.platform.files.FakeVideoAccess
import com.pocketvcr.core.platform.media.BlankImageBitmap
import com.pocketvcr.core.platform.media.FakeTapeLabels
import com.pocketvcr.feature.library.domain.DefaultTapeAvailability
import com.pocketvcr.feature.library.ui.label.LabelMakerModel.Event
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
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

@OptIn(ExperimentalCoroutinesApi::class)
class LabelMakerModelTest {
  private val dispatcher = StandardTestDispatcher()
  private val repository = FakeTapeRepository()
  private var membership = FakeMembershipRepository()

  @BeforeTest
  fun setUp() = Dispatchers.setMain(dispatcher)

  @AfterTest
  fun tearDown() = Dispatchers.resetMain()

  private fun test(body: suspend TestScope.() -> Unit) = runTest(dispatcher) { body() }

  private suspend fun tape(name: String? = null): Tape {
    val tape = repository.addVideo(VideoRef.Kept("kept-${repository.current.size}"), 7.minutes)
    if (name != null) repository.rename(tape.id, name)
    return repository.current.first { it.id == tape.id }
  }

  private val labels = FakeTapeLabels()
  private val access = FakeVideoAccess()

  private fun TestScope.model(tape: Tape): LabelMakerModel =
    LabelMakerModel(repository, membership, labels, DefaultTapeAvailability(access), NoAnalytics).also {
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

  private fun stored(tape: Tape) = repository.current.first { it.id == tape.id }

  private fun owning(vararg packs: Pack) = Standing(ownership = Ownership(packs = packs.toSet()))

  @Test
  fun styles_toAGuest_areThePlainOneAndTheSoldOnesWithTheirPrices() =
    test {
      membership.prices =
        FakeMembershipRepository.pricesOf(StoreItem.OfPack(Pack.HorrorSleeves) to DisplayPrice("$0.99"))
      val model = model(tape())

      val styles = model.state.value.styles

      assertEquals(SleeveStyle.entries.toList(), styles.map { it.value })
      assertEquals(listOf(true, false, false, false, false), styles.map { it.usable })
      assertEquals(DisplayPrice("$0.99"), styles.first { it.value == SleeveStyle.Horror }.price)
      assertNull(styles.first { it.value == SleeveStyle.Action }.price)
    }

  @Test
  fun styles_whereNothingIsSold_areOnlyWhatIsOwned() =
    test {
      membership = FakeMembershipRepository(owning(Pack.WeddingSleeves), storeOpen = false)

      val styles = model(tape()).state.value.styles

      assertEquals(listOf(SleeveStyle.Plain, SleeveStyle.Wedding), styles.map { it.value })
    }

  @Test
  fun styles_ofAPackThatIsNotListed_leaveItOut() =
    test {
      membership = FakeMembershipRepository(stocked = setOf(Pack.PlainSleeves, Pack.HorrorSleeves))

      assertEquals(
        listOf(SleeveStyle.Plain, SleeveStyle.Horror),
        model(tape())
          .state.value.styles
          .map { it.value },
      )
    }

  @Test
  fun setStyle_owned_changesTheSleeveAndCanBeSaved() =
    test {
      membership.standing.value = owning(Pack.HorrorSleeves)
      val tape = tape("Cabin")
      val model = model(tape)

      model.setStyle(SleeveStyle.Horror)
      assertTrue(model.state.value.changed)
      model.save()
      runCurrent()

      assertEquals(SleeveStyle.Horror, stored(tape).sleeveStyle)
    }

  @Test
  fun setStyle_notOwned_opensItsPackAndLeavesTheTapeAlone() =
    test {
      val model = model(tape())
      val events = eventsOf(model)

      model.setStyle(SleeveStyle.Action)
      runCurrent()

      assertEquals(listOf<Event>(Event.OpenPack(Pack.ActionSleeves)), events)
      assertEquals(SleeveStyle.Plain, model.state.value.style)
      assertFalse(model.state.value.changed)
    }

  @Test
  fun setStyle_withTheStoreOwned_usesAnyStyle() =
    test {
      membership.standing.value = Standing(ownership = Ownership(ownsTheStore = true))
      val model = model(tape())

      model.setStyle(SleeveStyle.Workout)

      assertEquals(SleeveStyle.Workout, model.state.value.style)
    }

  @Test
  fun styles_afterARefund_keepTheStyleInUseUntilItIsChanged() =
    test {
      val tape = tape()
      repository.relabel(tape.id, null, tape.sleeve, SleeveStyle.Horror, listOf(LabelSticker.Scary))
      val model = model(tape)

      assertTrue(
        model.state.value.styles
          .first { it.value == SleeveStyle.Horror }
          .usable,
      )
      assertEquals(listOf(LabelSticker.Scary), model.state.value.tray)

      model.setStyle(SleeveStyle.Plain)
      model.setStyle(SleeveStyle.Horror)

      assertEquals(SleeveStyle.Horror, model.state.value.style)
    }

  @Test
  fun tray_isTheStickersOfTheOwnedPacks() =
    test {
      membership.standing.value = owning(Pack.ActionSleeves)

      assertEquals(LabelSticker.of(SleeveStyle.Action), model(tape()).state.value.tray)
    }

  @Test
  fun toggleSticker_puttingOnAThird_takesTheOldestOff() =
    test {
      membership.standing.value = owning(Pack.HorrorSleeves)
      val tape = tape()
      val model = model(tape)

      model.toggleSticker(LabelSticker.Scary)
      model.toggleSticker(LabelSticker.Midnight)
      model.toggleSticker(LabelSticker.LightsOff)
      assertEquals(listOf(LabelSticker.Midnight, LabelSticker.LightsOff), model.state.value.stickers)

      model.toggleSticker(LabelSticker.Midnight)
      model.save()
      runCurrent()

      assertEquals(listOf(LabelSticker.LightsOff), stored(tape).stickers)
    }

  @Test
  fun toggleSticker_ofAPackThatIsNotOwned_doesNothing() =
    test {
      val model = model(tape())

      model.toggleSticker(LabelSticker.Boom)

      assertEquals(emptyList(), model.state.value.stickers)
    }

  private suspend fun outdatedTape(): Tape {
    val tape = tape()
    repository.setLabelSource(tape.id, LabelSource(PartId("older"), Duration.ZERO))
    return tape
  }

  @Test
  fun open_pictureOfAnotherFirstVideo_showsTheRowWithTheCurrentPicture() =
    test {
      val picture = BlankImageBitmap()
      labels.picture = picture

      val model = model(outdatedTape())

      assertTrue(model.state.value.pictureRow)
      assertTrue(model.state.value.pictureOutdated)
      assertEquals(picture, model.state.value.picture)
    }

  @Test
  fun open_pictureOfTheFirstVideo_hidesTheRow() =
    test {
      val tape = tape()
      repository.setLabelSource(tape.id, LabelSource(tape.parts.first().id, Duration.ZERO))

      val model = model(tape)

      assertFalse(model.state.value.pictureRow)
    }

  @Test
  fun open_firstVideoIsMissing_hidesTheRow() =
    test {
      val tape = outdatedTape()
      access.gone = setOf(tape.parts.first().video)

      val model = model(tape)

      assertFalse(model.state.value.pictureRow)
    }

  @Test
  fun useFirstPicture_outdatedPicture_showsTheNewOneAndKeepsTheRow() =
    test {
      val tape = outdatedTape()
      val model = model(tape)
      val made = BlankImageBitmap()
      labels.picture = made

      model.useFirstPicture()
      runCurrent()

      assertEquals(listOf(tape.id), labels.updated)
      assertEquals(made, model.state.value.picture)
      assertFalse(model.state.value.pictureOutdated)
      assertTrue(model.state.value.pictureRow)
      assertFalse(model.state.value.remaking)
    }

  @Test
  fun useFirstPicture_pictureCannotBeMade_saysSoAndKeepsTheOffer() =
    test {
      val model = model(outdatedTape())
      val events = eventsOf(model)

      model.useFirstPicture()
      runCurrent()

      assertEquals(listOf<Event>(Event.Failed), events)
      assertTrue(model.state.value.pictureOutdated)
    }

  @Test
  fun useFirstPicture_tappedTwiceAtOnce_asksOnce() =
    test {
      val model = model(outdatedTape())
      labels.picture = BlankImageBitmap()

      model.useFirstPicture()
      model.useFirstPicture()
      runCurrent()

      assertEquals(1, labels.updated.size)
    }

  @Test
  fun useFirstPicture_pictureIsCurrent_asksForNothing() =
    test {
      val model = model(tape())

      model.useFirstPicture()
      runCurrent()

      assertEquals(emptyList(), labels.updated)
    }
}
