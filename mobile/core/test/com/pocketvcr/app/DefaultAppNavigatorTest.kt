package com.pocketvcr.app

import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.geometry.Rect
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import com.pocketvcr.core.data.analytics.FakeAnalytics
import com.pocketvcr.core.model.analytics.AnalyticsEvent
import com.pocketvcr.core.model.analytics.ScreenKind
import com.pocketvcr.core.model.config.StoreTarget
import com.pocketvcr.core.model.store.Pack
import com.pocketvcr.core.model.store.PackKind
import com.pocketvcr.core.model.store.StoreItem
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.designsystem.theme.SleeveColor
import com.pocketvcr.navigation.AppIconRoute
import com.pocketvcr.navigation.CardRoute
import com.pocketvcr.navigation.CategoryRoute
import com.pocketvcr.navigation.InternalSettingsRoute
import com.pocketvcr.navigation.IntroRoute
import com.pocketvcr.navigation.JoinedRoute
import com.pocketvcr.navigation.LabelMakerRoute
import com.pocketvcr.navigation.LicencesRoute
import com.pocketvcr.navigation.OwnStoreRoute
import com.pocketvcr.navigation.PackRoute
import com.pocketvcr.navigation.PlayerEntry
import com.pocketvcr.navigation.PlayerRoute
import com.pocketvcr.navigation.SettingsRoute
import com.pocketvcr.navigation.ShelfRoute
import com.pocketvcr.navigation.StoreRoute
import com.pocketvcr.navigation.TapeContentsRoute
import com.pocketvcr.navigation.TrimOrigin
import com.pocketvcr.navigation.TrimRoute
import com.pocketvcr.navigation.VideoGridRoute
import com.pocketvcr.navigation.toStoreTarget
import com.pocketvcr.ui.sleeve.SleeveOrigin
import com.pocketvcr.ui.sleeve.SleevePrint
import com.pocketvcr.ui.taping.TapingStage
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

private val Tape = TapeId("tape-1")
private val OtherTape = TapeId("tape-2")
private val Print = SleevePrint("Aug 14, 2024", "Wednesday evening", "2 min", SleeveColor.Teal, picture = null)
private val Origin = SleeveOrigin(sleeve = Rect(1f, 2f, 3f, 4f), cassette = Rect(2f, 2f, 5f, 4f), print = Print)

@OptIn(ExperimentalCoroutinesApi::class)
class DefaultAppNavigatorTest {
  private val backStack = NavBackStack<NavKey>(ShelfRoute)
  private val navigator = DefaultAppNavigator(backStack)
  private val analytics = FakeAnalytics()

  @Test
  fun playerCovered_isTrueOnlyWhileAnotherScreenIsOnThePlayer() {
    navigator.toPlayer(Tape)
    assertFalse(navigator.playerCovered)

    navigator.toExport(Tape)
    assertTrue(navigator.playerCovered)

    navigator.back()
    assertFalse(navigator.playerCovered)
  }

  @Test
  fun toPlayer_fromTheShelf_pushesThePlayerForThatTape() {
    navigator.toPlayer(Tape, PlayerEntry.FromShelf)

    assertEquals(listOf(ShelfRoute, PlayerRoute(Tape)), backStack.toList())
  }

  @Test
  fun toPlayer_whileAPlayerIsOnTop_keepsTheTapeThatIsInTheDeck() {
    navigator.toPlayer(Tape, PlayerEntry.FromShelf)
    navigator.toPlayer(OtherTape, PlayerEntry.FromShelf)

    assertEquals(listOf(ShelfRoute, PlayerRoute(Tape)), backStack.toList())
  }

  @Test
  fun toPlayer_fromVideoGrid_replacesGrid() {
    navigator.toVideoGrid()
    navigator.toPlayer(Tape, PlayerEntry.FromShelf)

    assertEquals(listOf(ShelfRoute, PlayerRoute(Tape)), backStack.toList())
  }

  @Test
  fun takeBrowsed_afterTheGridWasOpenedWithVideos_handsThemOverOnce() {
    val brought = listOf<VideoRef>(VideoRef.Uri("content://picked/0"), VideoRef.Uri("content://picked/1"))
    navigator.toVideoGrid(browsed = brought)

    assertEquals(listOf(ShelfRoute, VideoGridRoute()), backStack.toList())
    assertEquals(brought, navigator.takeBrowsed())
    assertEquals(emptyList(), navigator.takeBrowsed())
  }

  @Test
  fun takeBrowsed_afterAGridThatNeverTookItsVideosWasLeftAndOneOpenedWithNone_hasNothing() {
    navigator.toVideoGrid(browsed = listOf(VideoRef.Uri("content://picked/0")))
    navigator.back()

    navigator.toVideoGrid()

    assertEquals(emptyList(), navigator.takeBrowsed())
  }

  @Test
  fun toTapeContents_pushesTheListOfThatTape() {
    navigator.toTapeContents(Tape)

    assertEquals(listOf(ShelfRoute, TapeContentsRoute(Tape)), backStack.toList())
  }

  @Test
  fun toVideoGrid_toAddToATape_pushesTheGridForThatTape() {
    navigator.toVideoGrid(addTo = Tape)

    assertEquals(listOf(ShelfRoute, VideoGridRoute(Tape)), backStack.toList())
  }

  @Test
  fun toTrim_withTheDefaults_pushesTheTrimRouteFromTheShelf() {
    navigator.toTrim(Tape, PartId("p"))

    assertEquals(listOf(ShelfRoute, TrimRoute(Tape, PartId("p"))), backStack.toList())
  }

  @Test
  fun returnToPlayer_fromTheTrimScreen_popsItAndOpensThePlayerWoundToThatVideo() {
    navigator.toTrim(Tape, PartId("p"), from = TrimOrigin.Player)

    navigator.returnToPlayer(Tape, PartId("p"))

    assertEquals(listOf(ShelfRoute, PlayerRoute(Tape, PlayerEntry.AtPart(PartId("p")))), backStack.toList())
  }

  @Test
  fun leaveTrim_twice_popsTheTrimScreenOnce() {
    navigator.toTapeContents(Tape)
    navigator.toTrim(Tape, PartId("p"))

    navigator.leaveTrim()
    navigator.leaveTrim()

    assertEquals(listOf<NavKey>(ShelfRoute, TapeContentsRoute(Tape)), backStack.toList())
  }

  @Test
  fun leaveTrim_declinedWhileATapingIsUp_canBeRepeatedAndPopsOnceItIsGone() {
    navigator.toTrim(Tape, PartId("p"))
    navigator.taping.begin(Print, cell = null)

    navigator.leaveTrim()
    navigator.leaveTrim()
    assertEquals(listOf(ShelfRoute, TrimRoute(Tape, PartId("p"))), backStack.toList())

    navigator.taping.clear()
    navigator.leaveTrim()

    assertEquals(listOf<NavKey>(ShelfRoute), backStack.toList())
  }

  @Test
  fun returnToPlayer_withoutTheTrimScreenOnTop_leavesTheOtherScreenAndOpensThePlayer() {
    navigator.toTapeContents(Tape)

    navigator.returnToPlayer(Tape, PartId("p"))

    assertEquals(
      listOf(ShelfRoute, TapeContentsRoute(Tape), PlayerRoute(Tape, PlayerEntry.AtPart(PartId("p")))),
      backStack.toList(),
    )
  }

  @Test
  fun toVideoGrid_twice_pushesItOnce() {
    navigator.toVideoGrid()
    navigator.toVideoGrid()

    assertEquals(listOf(ShelfRoute, VideoGridRoute()), backStack.toList())
  }

  @Test
  fun toLabelMaker_fromThePlayer_pushesItForThatTape() {
    navigator.toPlayer(Tape, PlayerEntry.FromShelf)
    navigator.toLabelMaker(Tape)

    assertEquals(listOf(ShelfRoute, PlayerRoute(Tape), LabelMakerRoute(Tape)), backStack.toList())
  }

  @Test
  fun toPack_throughTheStore_pushesTheCategoryThenThePackThenItsTakeover() {
    navigator.toStore()
    navigator.toCategory(PackKind.Decks)
    navigator.toPack(Pack.RecRoom)
    navigator.toJoined(StoreItem.OfPack(Pack.RecRoom))

    assertEquals(
      listOf(
        ShelfRoute,
        StoreRoute,
        CategoryRoute(PackKind.Decks),
        PackRoute(Pack.RecRoom),
        JoinedRoute(StoreItem.OfPack(Pack.RecRoom)),
      ),
      backStack.toList(),
    )
  }

  @Test
  fun toOwnStore_twice_pushesItOnce() {
    navigator.toOwnStore()
    navigator.toOwnStore()

    assertEquals(listOf(ShelfRoute, OwnStoreRoute), backStack.toList())
  }

  @Test
  fun toSettings_twice_pushesItOnce() {
    navigator.toSettings()
    navigator.toSettings()

    assertEquals(listOf(ShelfRoute, SettingsRoute), backStack.toList())
  }

  @Test
  fun toSettings_withTwoPanes_opensLicencesBesideIt() {
    navigator.windowChanged(twoPane = true)

    navigator.toSettings()
    navigator.toSettings()

    assertEquals(listOf(ShelfRoute, SettingsRoute, LicencesRoute), backStack.toList())
  }

  @Test
  fun back_fromSettingsAndLicencesSideBySide_leavesBoth() {
    navigator.windowChanged(twoPane = true)
    navigator.toSettings()

    navigator.back()

    assertEquals(listOf<NavKey>(ShelfRoute), backStack.toList())
  }

  @Test
  fun back_fromLicencesWithOnePane_returnsToSettings() {
    navigator.toSettings()
    navigator.toLicences()

    navigator.back()

    assertEquals(listOf(ShelfRoute, SettingsRoute), backStack.toList())
  }

  @Test
  fun windowChanged_gainsASecondPaneOnSettings_opensLicencesBesideIt() {
    navigator.toSettings()

    navigator.windowChanged(twoPane = true)

    assertEquals(listOf(ShelfRoute, SettingsRoute, LicencesRoute), backStack.toList())
  }

  @Test
  fun windowChanged_losesItsSecondPane_keepsLicencesOverSettings() {
    navigator.windowChanged(twoPane = true)
    navigator.toSettings()

    navigator.windowChanged(twoPane = false)
    navigator.back()

    assertEquals(listOf(ShelfRoute, SettingsRoute), backStack.toList())
  }

  @Test
  fun toAppIcon_fromTheTwoPanes_goesOverBothAndComesBackToThem() {
    navigator.windowChanged(twoPane = true)
    navigator.toSettings()

    navigator.toAppIcon()
    navigator.back()

    assertEquals(listOf(ShelfRoute, SettingsRoute, LicencesRoute), backStack.toList())
  }

  @Test
  fun leaveIntro_introIsRoot_replacesItWithShelf() {
    val introBackStack = NavBackStack<NavKey>(IntroRoute())

    DefaultAppNavigator(introBackStack).leaveIntro()

    assertEquals(listOf<NavKey>(ShelfRoute), introBackStack.toList())
  }

  @Test
  fun leaveIntro_firstLaunchIntroWithSplashIsRoot_replacesItWithShelf() {
    val introBackStack = NavBackStack<NavKey>(IntroRoute(splash = true))

    DefaultAppNavigator(introBackStack).leaveIntro()

    assertEquals(listOf<NavKey>(ShelfRoute), introBackStack.toList())
  }

  @Test
  fun leaveIntro_introNotOnTop_doesNothing() {
    navigator.toSettings()
    navigator.leaveIntro()

    assertEquals(listOf(ShelfRoute, SettingsRoute), backStack.toList())
  }

  @Test
  fun leaveIntro_openedFromSettings_returnsToSettings() {
    navigator.toSettings()
    navigator.toIntro()
    navigator.leaveIntro()

    assertEquals(listOf(ShelfRoute, SettingsRoute), backStack.toList())
  }

  @Test
  fun toLicences_calledTwice_pushesOnce() {
    navigator.toSettings()
    navigator.toLicences()
    navigator.toLicences()

    assertEquals(listOf(ShelfRoute, SettingsRoute, LicencesRoute), backStack.toList())
  }

  @Test
  fun toInternalSettings_calledTwice_pushesOnce() {
    navigator.toSettings()
    navigator.toInternalSettings()
    navigator.toInternalSettings()

    assertEquals(listOf(ShelfRoute, SettingsRoute, InternalSettingsRoute), backStack.toList())
  }

  @Test
  fun toAppIcon_calledTwice_pushesOnce() {
    navigator.toSettings()
    navigator.toAppIcon()
    navigator.toAppIcon()

    assertEquals(listOf(ShelfRoute, SettingsRoute, AppIconRoute), backStack.toList())
  }

  @Test
  fun toIntro_fromSettings_pushesIntro() {
    navigator.toSettings()
    navigator.toIntro()

    assertEquals(listOf(ShelfRoute, SettingsRoute, IntroRoute()), backStack.toList())
  }

  @Test
  fun back_fromThePlayer_returnsToTheShelf() {
    navigator.toPlayer(Tape, PlayerEntry.FromShelf)
    navigator.back()

    assertEquals(listOf<NavKey>(ShelfRoute), backStack.toList())
  }

  @Test
  fun toTrim_fromThePlayer_takesThePlayersPlace() {
    navigator.toPlayer(Tape, PlayerEntry.FromShelf)
    navigator.toTrim(Tape, PartId("p"), at = null, from = TrimOrigin.Player)

    assertEquals(listOf(ShelfRoute, TrimRoute(Tape, PartId("p"), null, TrimOrigin.Player)), backStack.toList())
  }

  @Test
  fun toTrim_fromTheShelf_keepsWhatIsUnderIt() {
    navigator.toTapeContents(Tape)
    navigator.toTrim(Tape, PartId("p"))

    assertEquals(listOf(ShelfRoute, TapeContentsRoute(Tape), TrimRoute(Tape, PartId("p"))), backStack.toList())
  }

  @Test
  fun playerOrigin_givenBeforeToPlayer_isHandedOverOnce() {
    navigator.playerOrigin.give(Tape, Origin)
    navigator.toPlayer(Tape, PlayerEntry.FromShelf)

    assertEquals(Origin, navigator.playerOrigin.take(Tape))
    assertNull(navigator.playerOrigin.take(Tape))
  }

  @Test
  fun playerOrigin_givenWhileAPlayerIsOnTop_isNotHandedToTheNextPlayer() {
    navigator.toPlayer(Tape, PlayerEntry.FromShelf)
    navigator.playerOrigin.give(OtherTape, Origin)
    navigator.toPlayer(OtherTape, PlayerEntry.FromShelf)
    navigator.back()
    navigator.toPlayer(OtherTape, PlayerEntry.FromShelf)

    assertNull(navigator.playerOrigin.take(OtherTape))
  }

  @Test
  fun playerOrigin_givenForAnotherTape_isHandedToNeitherPlayer() {
    navigator.playerOrigin.give(Tape, Origin)
    navigator.toPlayer(OtherTape, PlayerEntry.FromShelf)

    assertNull(navigator.playerOrigin.take(OtherTape))

    navigator.back()
    navigator.toPlayer(Tape, PlayerEntry.FromShelf)

    assertNull(navigator.playerOrigin.take(Tape))
  }

  @Test
  fun shelveNewTape_fromTheGridWhileTaping_leavesTheShelfOnTopAndNamesTheTape() {
    navigator.toVideoGrid()
    navigator.taping.begin(Print, cell = Rect(0f, 0f, 10f, 10f))

    navigator.shelveNewTape(Tape)

    assertEquals(listOf<NavKey>(ShelfRoute), backStack.toList())
    assertEquals(Tape, navigator.taping.run?.tape)
    assertNull(navigator.taping.requested)
  }

  @Test
  fun leaveGrid_openedFromTheShelfWhileTaping_popsTheGridAndRewindsTheTaping() {
    navigator.toVideoGrid(OtherTape)
    navigator.taping.begin(Print, cell = null)

    navigator.leaveGrid()

    assertEquals(listOf<NavKey>(ShelfRoute), backStack.toList())
    assertEquals(true, navigator.taping.run?.rewinding)
  }

  @Test
  fun leaveGrid_openedFromAnotherScreen_goesBackToThatScreen() {
    navigator.toSettings()
    navigator.toVideoGrid(OtherTape)
    navigator.taping.begin(Print, cell = null)

    navigator.leaveGrid()

    assertEquals(listOf<NavKey>(ShelfRoute, SettingsRoute), backStack.toList())
  }

  @Test
  fun leaveGrid_withNoTaping_popsTheGridAndLeavesNoRun() {
    navigator.toVideoGrid(OtherTape)

    navigator.leaveGrid()

    assertEquals(listOf<NavKey>(ShelfRoute), backStack.toList())
    assertNull(navigator.taping.run)
  }

  @Test
  fun shelveNewTape_withNoTapingGoing_asksTheShelfToTapeIt() {
    navigator.toVideoGrid()

    navigator.shelveNewTape(Tape)

    assertEquals(listOf<NavKey>(ShelfRoute), backStack.toList())
    assertNull(navigator.taping.run)
    assertEquals(Tape, navigator.taping.requested)
  }

  @Test
  fun back_whileTheTapeIsBeingMade_staysOnTheGrid() {
    navigator.toVideoGrid()
    navigator.taping.begin(Print, cell = null)

    navigator.back()

    assertEquals(listOf(ShelfRoute, VideoGridRoute()), backStack.toList())
    assertEquals(TapingStage.Printing, navigator.taping.run?.stage)
  }

  @Test
  fun back_onceTheTapeIsMade_skipsToItOnTheShelf() {
    navigator.toVideoGrid()
    navigator.taping.begin(Print, cell = null)
    navigator.taping.stageEnded(TapingStage.Printing)
    navigator.taping.stageEnded(TapingStage.Rolling)
    navigator.shelveNewTape(Tape)

    navigator.back()

    assertEquals(listOf<NavKey>(ShelfRoute), backStack.toList())
    assertNull(navigator.taping.run)
  }

  @Test
  fun back_atTheRoot_keepsTheRoot() {
    navigator.back()

    assertEquals(listOf<NavKey>(ShelfRoute), backStack.toList())
  }

  @Test
  fun toStoreTarget_eachTarget_opensItsScreen() {
    val opened =
      mapOf(
        StoreTarget.Store to StoreRoute,
        StoreTarget.Card to CardRoute,
        StoreTarget.OwnTheStore to OwnStoreRoute,
        StoreTarget.Category(PackKind.Formats) to CategoryRoute(PackKind.Formats),
        StoreTarget.OfPack(Pack.Hi8) to PackRoute(Pack.Hi8),
      )

    opened.forEach { (target, route) ->
      val stack = NavBackStack<NavKey>(ShelfRoute)
      DefaultAppNavigator(stack).toStoreTarget(target)

      assertEquals(listOf(ShelfRoute, route), stack.toList(), "$target")
    }
  }

  @Test
  fun toStoreTarget_bundle_opensItsKindsCategory() {
    navigator.toStoreTarget(StoreTarget.Bundle(PackKind.Sleeves))

    assertEquals(listOf(ShelfRoute, CategoryRoute(PackKind.Sleeves)), backStack.toList())
  }

  private fun counting(block: suspend TestScope.() -> Unit) =
    runTest(UnconfinedTestDispatcher()) {
      backgroundScope.launch { navigator.countScreenViews(analytics) }
      block()
    }

  private fun TestScope.settle() {
    Snapshot.sendApplyNotifications()
    runCurrent()
  }

  private fun counted(): List<ScreenKind> = analytics.all<AnalyticsEvent.ScreenView>().map { it.screen }

  @Test
  fun countScreenViews_atStart_countsTheScreenOnTop() =
    counting {
      settle()

      assertEquals(listOf(ScreenKind.Shelf), counted())
    }

  @Test
  fun countScreenViews_onEachNewScreen_countsItOnce() =
    counting {
      navigator.toStore()
      settle()
      navigator.toCard()
      settle()
      navigator.back()
      settle()

      assertEquals(listOf(ScreenKind.Shelf, ScreenKind.Store, ScreenKind.Card, ScreenKind.Store), counted())
    }

  @Test
  fun countScreenViews_anotherRouteOfTheSameScreen_isNotCountedAgain() =
    counting {
      navigator.toPack(Pack.entries.first())
      settle()
      navigator.toPack(Pack.entries.last())
      settle()

      assertEquals(listOf(ScreenKind.Shelf, ScreenKind.Pack), counted())
    }

  @Test
  fun countScreenViews_routeThatIsNotCounted_countsNothingAndTheScreenUnderItCountsAgain() =
    counting {
      navigator.toSettings()
      settle()
      navigator.toInternalSettings()
      settle()
      navigator.back()
      settle()

      assertEquals(listOf(ScreenKind.Shelf, ScreenKind.Settings, ScreenKind.Settings), counted())
    }

  @Test
  fun countScreenViews_changesInOneSnapshotApply_countOnlyWhereTheyEnd() =
    counting {
      navigator.toVideoGrid()
      navigator.toPlayer(TapeId("tape-1"), PlayerEntry.FromShelf)
      settle()

      assertEquals(listOf(ScreenKind.Shelf, ScreenKind.Player), counted())
    }

  @Test
  fun countScreenViews_leaveIntroAsTheRoot_countsTheShelfOnce() {
    val introStack = NavBackStack<NavKey>(IntroRoute())
    val introNavigator = DefaultAppNavigator(introStack)
    runTest(UnconfinedTestDispatcher()) {
      backgroundScope.launch { introNavigator.countScreenViews(analytics) }
      settle()
      introNavigator.leaveIntro()
      settle()

      assertEquals(listOf(ScreenKind.Intro, ScreenKind.Shelf), counted())
    }
  }

  @Test
  fun countScreenViews_toSettingsWithTwoPanes_countsOnlyLicences() =
    counting {
      navigator.windowChanged(twoPane = true)
      settle()
      navigator.toSettings()
      settle()

      assertEquals(listOf(ScreenKind.Shelf, ScreenKind.Licences), counted())
    }
}
