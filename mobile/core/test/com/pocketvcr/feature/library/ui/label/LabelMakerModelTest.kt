package com.pocketvcr.feature.library.ui.label

import com.pocketvcr.core.data.analytics.NoAnalytics
import com.pocketvcr.core.data.membership.FakeMembershipRepository
import com.pocketvcr.core.data.settings.FakeSettingsRepository
import com.pocketvcr.core.data.tape.FakeTapeRepository
import com.pocketvcr.core.data.tape.addVideo
import com.pocketvcr.core.domain.membership.GateAnswer
import com.pocketvcr.core.domain.membership.GateAside
import com.pocketvcr.core.domain.membership.GateRequest
import com.pocketvcr.core.domain.membership.GateRequests
import com.pocketvcr.core.domain.tape.play.DefaultTapeAvailability
import com.pocketvcr.core.domain.tape.sleeve.FakeTapeLabels
import com.pocketvcr.core.model.membership.Gate
import com.pocketvcr.core.model.membership.Standing
import com.pocketvcr.core.model.store.DisplayPrice
import com.pocketvcr.core.model.store.Ownership
import com.pocketvcr.core.model.store.Pack
import com.pocketvcr.core.model.store.StoreItem
import com.pocketvcr.core.model.tape.LabelOrigin
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.TapeCase
import com.pocketvcr.core.model.tape.sleeve.LabelSticker
import com.pocketvcr.core.model.tape.sleeve.Sleeve
import com.pocketvcr.core.model.tape.sleeve.SleeveStyle
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.media.BlankImageBitmap
import com.pocketvcr.core.platform.media.copies.FakeTapeCopies
import com.pocketvcr.core.platform.video.FakeVideoAccess
import com.pocketvcr.feature.library.ui.label.LabelMakerModel.Event
import com.pocketvcr.testing.ModelTest
import com.pocketvcr.testing.collected
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

class LabelMakerModelTest : ModelTest() {
  private val repository = FakeTapeRepository()
  private var membership = FakeMembershipRepository()

  private suspend fun tape(name: String? = null): Tape {
    val tape = repository.addVideo(VideoRef.Kept("kept-${repository.current.size}"), 7.minutes)
    if (name != null) repository.rename(tape.id, name)
    return repository.current.first { it.id == tape.id }
  }

  private val labels = FakeTapeLabels()
  private val access = FakeVideoAccess()
  private val gates = GateRequests()
  private val settings = FakeSettingsRepository()

  private fun TestScope.model(tape: Tape): LabelMakerModel =
    LabelMakerModel(
      tape.id,
      repository,
      membership,
      labels,
      DefaultTapeAvailability(access, FakeTapeCopies()),
      NoAnalytics,
      gates,
      settings,
    ).also { runCurrent() }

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
      val events = collected(model.events)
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
      val events = collected(model.events)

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
      val events = collected(model.events)

      repository.remove(tape.id)
      runCurrent()

      assertEquals(listOf<Event>(Event.Close), events)
    }

  @Test
  fun save_newName_renamesAndCloses() =
    test {
      val tape = tape()
      val model = model(tape)
      val events = collected(model.events)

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
      val events = collected(model.events)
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
      val events = collected(model.events)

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
      val events = collected(model.events)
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
      val events = collected(model.events)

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
      repository.relabel(tape.id, null, tape.sleeve, SleeveStyle.Horror, TapeCase.Sleeve, listOf(LabelSticker.Scary))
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
    repository.setLabelOrigin(tape.id, LabelOrigin(PartId("older"), Duration.ZERO))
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
      repository.setLabelOrigin(tape.id, LabelOrigin(tape.parts.first().id, Duration.ZERO))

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
      val events = collected(model.events)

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

  private fun storedCase(tape: Tape) = stored(tape).case

  private val member = Standing(hasCard = true)

  // Stands in for the gate's sheet: holds each request the model makes.
  private fun TestScope.sheet(): List<GateRequest> = collected(gates.requests.map { listOf(it) })

  @Test
  fun setCase_aGuestPicksTheCase_previewsItLockedAndStoresNothing() =
    test {
      val tape = tape("Lake")
      val model = model(tape)
      val asked = sheet()

      model.setCase(TapeCase.Clamshell)

      assertEquals(TapeCase.Clamshell, model.state.value.case)
      assertTrue(model.state.value.caseLocked)
      assertTrue(model.state.value.changed)
      assertEquals(emptyList(), asked)
      assertEquals(TapeCase.Sleeve, storedCase(tape))
    }

  @Test
  fun save_aGuestInTheCase_asksTheMembersGateAndStoresNothing() =
    test {
      val tape = tape("Lake")
      val model = model(tape)
      val events = collected(model.events)
      val asked = sheet()

      model.setCase(TapeCase.Clamshell)
      model.setName("Lake weekend")
      model.save()
      runCurrent()

      assertEquals(listOf(Gate.MembersPack), asked.map { it.gate })
      assertEquals(GateAside.SaveInSleeve, asked.single().aside)
      assertEquals("Lake", storedName(tape))
      assertEquals(TapeCase.Sleeve, storedCase(tape))
      assertEquals(emptyList(), events)
    }

  @Test
  fun useTheDate_aGuestInTheCase_asksTheMembersGateAndStoresNothing() =
    test {
      val tape = tape("Lake")
      val model = model(tape)
      val asked = sheet()

      model.setCase(TapeCase.Clamshell)
      model.useTheDate()
      runCurrent()

      assertEquals(listOf(Gate.MembersPack), asked.map { it.gate })
      assertEquals("Lake", storedName(tape))
    }

  @Test
  fun saveInTheSleeve_fromTheGate_storesTheLabelInTheSleeveAndCloses() =
    test {
      val tape = tape("Lake")
      val model = model(tape)
      val events = collected(model.events)
      val asked = sheet()

      model.setCase(TapeCase.Clamshell)
      model.setName("Lake weekend")
      model.save()
      runCurrent()
      asked.single().answer(GateAnswer.Aside)
      runCurrent()

      assertEquals("Lake weekend", storedName(tape))
      assertEquals(TapeCase.Sleeve, storedCase(tape))
      assertEquals(TapeCase.Sleeve, model.state.value.case)
      assertEquals(TapeCase.Sleeve, settings.settings.value.lastCase)
      assertEquals(listOf<Event>(Event.Saved), events)
    }

  @Test
  fun keepTryingItOn_fromTheGate_storesNothingAndKeepsTheCase() =
    test {
      val tape = tape("Lake")
      val model = model(tape)
      val events = collected(model.events)
      val asked = sheet()

      model.setCase(TapeCase.Clamshell)
      model.save()
      runCurrent()
      asked.single().answer(GateAnswer.Closed)
      runCurrent()

      assertEquals(TapeCase.Sleeve, storedCase(tape))
      assertEquals(TapeCase.Clamshell, model.state.value.case)
      assertEquals(emptyList(), events)
    }

  @Test
  fun cardBought_fromTheGate_storesTheLabelInTheCaseAndStaysOpen() =
    test {
      val tape = tape("Lake")
      val model = model(tape)
      val events = collected(model.events)
      val asked = sheet()

      model.setCase(TapeCase.Clamshell)
      model.setName("Lake weekend")
      model.save()
      runCurrent()
      membership.standing.value = member
      asked.single().answer(GateAnswer.Joined)
      runCurrent()

      assertEquals("Lake weekend", storedName(tape))
      assertEquals(TapeCase.Clamshell, storedCase(tape))
      assertFalse(model.state.value.caseLocked)
      assertFalse(model.state.value.changed)
      assertEquals(emptyList(), events)
    }

  @Test
  fun save_aMemberInTheCase_storesItWithNoGate() =
    test {
      membership.standing.value = member
      val tape = tape("Lake")
      val model = model(tape)
      val events = collected(model.events)
      val asked = sheet()

      model.setCase(TapeCase.Clamshell)
      assertFalse(model.state.value.caseLocked)
      model.save()
      runCurrent()

      assertEquals(emptyList(), asked)
      assertEquals(TapeCase.Clamshell, storedCase(tape))
      assertEquals(TapeCase.Clamshell, settings.settings.value.lastCase)
      assertEquals(listOf<Event>(Event.Saved), events)
    }

  @Test
  fun save_whenTheSettingsCannotBeWritten_storesTheLabelAndCloses() =
    test {
      membership.standing.value = member
      settings.failing = true
      val tape = tape("Lake")
      val model = model(tape)
      val events = collected(model.events)

      model.setCase(TapeCase.Clamshell)
      model.save()
      runCurrent()

      assertEquals(TapeCase.Clamshell, storedCase(tape))
      assertEquals(listOf<Event>(Event.Saved), events)
      assertFalse(model.state.value.saving)
    }

  @Test
  fun save_aMemberRelabellingATapeInItsOwnCase_keepsTheRememberedCase() =
    test {
      membership.standing.value = member
      settings.settings.value = settings.settings.value.copy(lastCase = TapeCase.Clamshell)
      val tape = tape("Lake")
      val model = model(tape)

      model.setName("Lake weekend")
      model.save()
      runCurrent()

      assertEquals("Lake weekend", storedName(tape))
      assertEquals(TapeCase.Sleeve, storedCase(tape))
      assertEquals(TapeCase.Clamshell, settings.settings.value.lastCase)
    }

  @Test
  fun save_afterARefund_keepsTheCaseTheTapeWears() =
    test {
      val tape = tape("Lake")
      repository.relabel(tape.id, "Lake", tape.sleeve, SleeveStyle.Plain, TapeCase.Clamshell, emptyList())
      val model = model(tape)
      val asked = sheet()

      assertEquals(TapeCase.Clamshell, model.state.value.case)
      assertFalse(model.state.value.caseLocked)
      assertTrue(model.state.value.showsCase)

      model.setName("Lake weekend")
      model.save()
      runCurrent()

      assertEquals(emptyList(), asked)
      assertEquals("Lake weekend", storedName(tape))
      assertEquals(TapeCase.Clamshell, storedCase(tape))
      // A guest's save is never remembered for new tapes.
      assertEquals(TapeCase.Sleeve, settings.settings.value.lastCase)
    }

  @Test
  fun showsCase_toAGuestWhereTheStoreIsClosed_isHidden() =
    test {
      membership = FakeMembershipRepository(storeOpen = false)
      val model = model(tape())

      assertFalse(model.state.value.showsCase)
    }

  @Test
  fun showsCase_toAMemberWhereTheStoreIsClosed_isShown() =
    test {
      membership = FakeMembershipRepository(member, storeOpen = false)
      val model = model(tape())

      assertTrue(model.state.value.showsCase)
    }
}
