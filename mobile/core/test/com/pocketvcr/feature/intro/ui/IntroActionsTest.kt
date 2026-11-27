package com.pocketvcr.feature.intro.ui

import androidx.lifecycle.viewModelScope
import com.pocketvcr.core.domain.analytics.AnalyticsEvent
import com.pocketvcr.core.domain.analytics.FakeAnalytics
import com.pocketvcr.core.domain.analytics.FakeUsageCounts
import com.pocketvcr.core.domain.settings.AppSettings
import com.pocketvcr.core.domain.settings.FakeSettingsRepository
import com.pocketvcr.core.domain.store.Pack
import com.pocketvcr.core.domain.store.PackKind
import com.pocketvcr.core.domain.store.StoreItem
import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.ui.components.SleeveOrigin
import com.pocketvcr.ui.navigation.AppNavigator
import com.pocketvcr.ui.navigation.PlayerEntry
import com.pocketvcr.ui.navigation.TapingSession
import com.pocketvcr.ui.navigation.TrimOrigin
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
import kotlin.time.Duration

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

  override fun toVideoGrid(
    addTo: TapeId?,
    browsed: List<VideoRef>,
  ) = Unit

  override fun takeBrowsed(): List<VideoRef> = emptyList()

  override fun toTapeContents(tape: TapeId) = Unit

  override fun toTrim(
    tape: TapeId,
    part: PartId,
    at: Duration?,
    from: TrimOrigin,
  ) = Unit

  override fun leaveTrim() = Unit

  override fun returnToPlayer(
    tape: TapeId,
    part: PartId,
  ) = Unit

  override fun leaveGrid() = Unit

  override fun toLabelMaker(tape: TapeId) = Unit

  override fun toExport(tape: TapeId) = Unit

  override fun toKitGallery() = Unit

  override fun toSettings() = Unit

  override fun toIntro() = Unit

  override fun toLicences() = Unit

  override fun toAppIcon() = Unit

  override fun toDeck() = Unit

  override fun toInternalSettings() = Unit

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
  private val usageCounts = FakeUsageCounts()
  private val analytics = FakeAnalytics()
  private val model = IntroModel(repository, usageCounts, analytics)
  private var page = 0

  private val actions =
    IntroActions(model, navigator, currentPage = { page }, scrollTo = { page = it })

  @BeforeTest
  fun setUp() = Dispatchers.setMain(dispatcher)

  @AfterTest
  fun tearDown() = Dispatchers.resetMain()

  @Test
  fun markSeen_called_storesIntroSeen() {
    model.markSeen(completed = true, lastCard = 2)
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
    model.markSeen(completed = true, lastCard = 2)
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

  @Test
  fun finish_fromTheLastCard_countsTheIntroAsCompleted_andASkipAsSkippedFromItsCard() {
    page = 2
    actions.handle(IntroAction.Finish)

    assertEquals(
      listOf<AnalyticsEvent>(AnalyticsEvent.IntroFinished(completed = true, lastCard = 2, replay = false)),
      analytics.events,
    )

    analytics.events.clear()
    page = 1
    IntroActions(model, navigator, currentPage = { page }, scrollTo = { page = it }).handle(IntroAction.Skip)

    assertEquals(
      listOf<AnalyticsEvent>(AnalyticsEvent.IntroFinished(completed = false, lastCard = 1, replay = false)),
      analytics.events,
    )
  }

  @Test
  fun noticeSeen_marksTheNoticeShown_once() {
    assertFalse(usageCounts.noticeShown.value)

    model.noticeSeen()
    dispatcher.scheduler.runCurrent()

    assertTrue(usageCounts.noticeShown.value)
  }

  @Test
  fun setUsageCounts_onTheLastCard_turnsTheSwitch() {
    actions.handle(IntroAction.SetUsageCounts(false))
    dispatcher.scheduler.runCurrent()

    assertFalse(usageCounts.on.value)
  }
}
