package com.pocketvcr.feature.intro.ui

import androidx.lifecycle.viewModelScope
import com.pocketvcr.core.domain.settings.AppSettings
import com.pocketvcr.core.domain.settings.FakeSettingsRepository
import com.pocketvcr.core.domain.store.Pack
import com.pocketvcr.core.domain.store.PackKind
import com.pocketvcr.core.domain.store.StoreItem
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.ui.components.SleeveOrigin
import com.pocketvcr.ui.navigation.AppNavigator
import com.pocketvcr.ui.navigation.PlayerEntry
import com.pocketvcr.ui.navigation.TapingSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private class FakeAppNavigator : AppNavigator {
  var introLeft = 0

  override fun leaveIntro() {
    introLeft++
  }

  override fun back() = Unit

  override fun toPlayer(
    tape: TapeId,
    entry: PlayerEntry,
    origin: SleeveOrigin?,
  ) = Unit

  override fun takePlayerOrigin(): SleeveOrigin? = null

  override val taping = TapingSession()

  override fun shelveNewTape(tape: TapeId) = Unit

  override fun toVideoGrid() = Unit

  override fun toLabelMaker(tape: TapeId) = Unit

  override fun toExport(tape: TapeId) = Unit

  override fun toKitGallery() = Unit

  override fun toSettings() = Unit

  override fun toIntro() = Unit

  override fun toLicences() = Unit

  override fun toAppIcon() = Unit

  override fun toDeck() = Unit

  override fun toStore() = Unit

  override fun toCard() = Unit

  override fun toCategory(kind: PackKind) = Unit

  override fun toPack(pack: Pack) = Unit

  override fun toOwnStore() = Unit

  override fun toJoined(item: StoreItem) = Unit
}

@OptIn(ExperimentalCoroutinesApi::class)
class IntroActionsTest {
  private val dispatcher = StandardTestDispatcher()
  private val repository = FakeSettingsRepository(AppSettings(introSeen = false))
  private val navigator = FakeAppNavigator()
  private val model = IntroModel(repository)
  private var page = 0

  private val actions =
    IntroActions(model, navigator, currentPage = { page }, scrollTo = { page = it })

  @BeforeTest
  fun setUp() = Dispatchers.setMain(dispatcher)

  @AfterTest
  fun tearDown() = Dispatchers.resetMain()

  @Test
  fun markSeen_called_storesIntroSeen() {
    model.markSeen()
    dispatcher.scheduler.runCurrent()

    assertTrue(repository.settings.value.introSeen)
  }

  @Test
  fun markSeen_notCalled_leavesIntroUnseen() {
    dispatcher.scheduler.runCurrent()

    assertFalse(repository.settings.value.introSeen)
  }

  @Test
  fun next_onFirstCard_goesToSecond() {
    actions.handle(IntroAction.Next)

    assertEquals(1, page)
  }

  @Test
  fun next_onLastCard_staysOnLast() {
    page = IntroCard.entries.lastIndex

    actions.handle(IntroAction.Next)

    assertEquals(IntroCard.entries.lastIndex, page)
  }

  @Test
  fun back_onSecondCard_goesToFirst() {
    page = 1

    actions.handle(IntroAction.Back)

    assertEquals(0, page)
  }

  @Test
  fun back_onFirstCard_staysOnFirst() {
    actions.handle(IntroAction.Back)

    assertEquals(0, page)
  }

  @Test
  fun skip_anyCard_marksSeenAndLeaves() {
    page = 1

    actions.handle(IntroAction.Skip)
    dispatcher.scheduler.runCurrent()

    assertTrue(repository.settings.value.introSeen)
    assertEquals(1, navigator.introLeft)
  }

  @Test
  fun skip_tappedTwice_marksSeenAndLeavesOnce() {
    actions.handle(IntroAction.Skip)
    actions.handle(IntroAction.Skip)
    dispatcher.scheduler.runCurrent()

    assertTrue(repository.settings.value.introSeen)
    assertEquals(1, navigator.introLeft)
  }

  @Test
  fun markSeen_scopeCancelledAtOnce_stillStores() {
    model.markSeen()
    model.viewModelScope.cancel()
    dispatcher.scheduler.runCurrent()

    assertTrue(repository.settings.value.introSeen)
  }

  @Test
  fun finish_lastCard_marksSeenAndLeaves() {
    page = IntroCard.entries.lastIndex

    actions.handle(IntroAction.Finish)
    dispatcher.scheduler.runCurrent()

    assertTrue(repository.settings.value.introSeen)
    assertEquals(1, navigator.introLeft)
  }
}
