package com.pocketvcr.feature.settings.ui

import androidx.lifecycle.viewModelScope
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import com.pocketvcr.core.domain.analytics.AnalyticsEvent
import com.pocketvcr.core.domain.analytics.FakeAnalytics
import com.pocketvcr.core.domain.analytics.FakeUsageCounts
import com.pocketvcr.core.domain.analytics.NoAnalytics
import com.pocketvcr.core.domain.analytics.SettingKey
import com.pocketvcr.core.domain.app.AppVersion
import com.pocketvcr.core.domain.appicon.AppIcon
import com.pocketvcr.core.domain.export.ExportState
import com.pocketvcr.core.domain.export.FakeExportSession
import com.pocketvcr.core.domain.library.LibraryAccess
import com.pocketvcr.core.domain.look.TapeSpeed
import com.pocketvcr.core.domain.membership.FakeMembershipRepository
import com.pocketvcr.core.domain.membership.RestoreFlow
import com.pocketvcr.core.domain.membership.RestoreNotice
import com.pocketvcr.core.domain.membership.RestoreOutcome
import com.pocketvcr.core.domain.membership.Standing
import com.pocketvcr.core.domain.settings.AppSettings
import com.pocketvcr.core.domain.settings.FakeSettingsRepository
import com.pocketvcr.core.domain.settings.SettingsRepository
import com.pocketvcr.core.domain.store.AppUserId
import com.pocketvcr.core.domain.store.BillingFailure
import com.pocketvcr.core.domain.tape.FakeTapeRepository
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.domain.tape.addVideo
import com.pocketvcr.core.platform.app.FakeAppInfo
import com.pocketvcr.core.platform.app.Link
import com.pocketvcr.core.platform.app.StoreListing
import com.pocketvcr.core.platform.appicon.FakeAppIconSwitcher
import com.pocketvcr.core.platform.crash.FakeCrashReports
import com.pocketvcr.core.platform.files.FakeVideoLibrary
import com.pocketvcr.core.platform.files.VideoLibraryPermission
import com.pocketvcr.core.platform.haptics.FakeHaptics
import com.pocketvcr.core.platform.sound.FakeSoundEffects
import com.pocketvcr.feature.intro.navigation.IntroRoute
import com.pocketvcr.feature.library.data.DefaultLibraryGrant
import com.pocketvcr.feature.library.navigation.ShelfRoute
import com.pocketvcr.feature.settings.navigation.AppIconRoute
import com.pocketvcr.feature.settings.navigation.LicencesRoute
import com.pocketvcr.ui.navigation.DefaultAppNavigator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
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

private val Stored = AppSettings(autoPlay = false, tapeSpeed = TapeSpeed.LP, wear = 0.2f)

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsModelTest {
  private val dispatcher = StandardTestDispatcher()
  private val repository = FakeSettingsRepository(Stored)
  private var haptics = FakeHaptics()
  private var sounds = FakeSoundEffects()
  private val library = FakeVideoLibrary()
  private val shelf = FakeTapeRepository()
  private val exports = FakeExportSession()
  private var appInfo = FakeAppInfo()
  private var appIcons = FakeAppIconSwitcher()
  private var membership = FakeMembershipRepository()
  private var crashReports = FakeCrashReports()
  private var usageCounts = FakeUsageCounts()
  private val analytics = FakeAnalytics()
  private val backStack = NavBackStack<NavKey>(ShelfRoute)
  private val navigator = DefaultAppNavigator(backStack)
  private val permission = FakePermission()
  private val effects = FakeEffects()

  @BeforeTest
  fun setUp() = Dispatchers.setMain(dispatcher)

  @AfterTest
  fun tearDown() = Dispatchers.resetMain()

  private fun test(body: suspend TestScope.() -> Unit) = runTest(dispatcher) { body() }

  private fun TestScope.model(repository: SettingsRepository = this@SettingsModelTest.repository): SettingsModel =
    SettingsModel(
      repository,
      haptics,
      sounds,
      DefaultLibraryGrant(library),
      shelf,
      exports,
      appInfo,
      appIcons,
      membership,
      RestoreFlow(membership, NoAnalytics),
      crashReports,
      usageCounts,
      analytics,
    ).also { runCurrent() }

  @Test
  fun state_whenOpened_showsTheStoredSettings() =
    test {
      assertEquals(Stored, model().state.value.settings)
    }

  @Test
  fun storedSettings_changedElsewhere_areShown() =
    test {
      val model = model()

      repository.update { it.copy(tvGlass = false) }
      runCurrent()

      assertEquals(Stored.copy(tvGlass = false), model.state.value.settings)
    }

  @Test
  fun setAutoPlay_on_isStoredAndShown() =
    test {
      val model = model()

      model.setAutoPlay(true)
      runCurrent()

      assertEquals(Stored.copy(autoPlay = true), repository.settings.value)
      assertEquals(repository.settings.value, model.state.value.settings)
    }

  @Test
  fun setAutoRewind_off_isStored() =
    test {
      val model = model()

      model.setAutoRewind(false)
      runCurrent()

      assertEquals(Stored.copy(autoRewind = false), repository.settings.value)
    }

  @Test
  fun setTapeSpeed_toEp_isStored() =
    test {
      val model = model()

      model.setTapeSpeed(TapeSpeed.EP)
      runCurrent()

      assertEquals(Stored.copy(tapeSpeed = TapeSpeed.EP), repository.settings.value)
    }

  @Test
  fun setTvGlass_off_isStored() =
    test {
      val model = model()

      model.setTvGlass(false)
      runCurrent()

      assertEquals(Stored.copy(tvGlass = false), repository.settings.value)
    }

  @Test
  fun setDeckSounds_off_storesIt() =
    test {
      val model = model()

      model.setDeckSounds(false)
      runCurrent()

      assertEquals(Stored.copy(deckSounds = false), repository.settings.value)
    }

  @Test
  fun state_storedDeckSoundsOff_showsOff() =
    test {
      repository.update { it.copy(deckSounds = false) }

      val model = model()

      assertFalse(model.state.value.settings.deckSounds)
    }

  @Test
  fun setVibration_off_isStored() =
    test {
      val model = model()

      model.setVibration(false)
      runCurrent()

      assertEquals(Stored.copy(vibration = false), repository.settings.value)
    }

  @Test
  fun state_onADeviceThatCanVibrate_offersVibration() =
    test {
      assertTrue(model().state.value.vibrationAvailable)
    }

  @Test
  fun state_onADeviceThatCannotVibrate_doesNotOfferVibration() =
    test {
      haptics = FakeHaptics(available = false)

      assertFalse(model().state.value.vibrationAvailable)
    }

  @Test
  fun state_soundAvailable_showsTheDeckSoundsRow() =
    test {
      assertTrue(model().state.value.soundAvailable)
    }

  @Test
  fun state_soundUnavailable_hidesTheDeckSoundsRow() =
    test {
      sounds = FakeSoundEffects(available = false)

      assertFalse(model().state.value.soundAvailable)
    }

  @Test
  fun setWear_isShownAtOnceAndThenStored() =
    test {
      val model = model()

      model.setWear(0.8f)

      assertEquals(0.8f, model.state.value.settings.wear)
      runCurrent()
      assertEquals(Stored.copy(wear = 0.8f), repository.settings.value)
    }

  @Test
  fun setWear_pastTheEnds_isHeldWithinThem() =
    test {
      val model = model()

      model.setWear(1.5f)
      runCurrent()

      assertEquals(1f, repository.settings.value.wear)
    }

  @Test
  fun setWear_whileAWriteIsUnderWay_storesOnlyTheLastValue() =
    test {
      val slow = GatedSettingsRepository(Stored)
      val model = model(slow)

      model.setWear(0.4f)
      runCurrent()
      model.setWear(0.5f)
      model.setWear(0.6f)
      slow.letOneWriteThrough()
      runCurrent()

      assertEquals(0.6f, model.state.value.settings.wear)

      slow.letOneWriteThrough()
      runCurrent()

      assertEquals(listOf(0.4f, 0.6f), slow.writtenWear)
      assertEquals(0.6f, model.state.value.settings.wear)
    }

  @Test
  fun setWear_thenAnotherSettingChanges_keepsTheWearShown() =
    test {
      val slow = GatedSettingsRepository(Stored)
      val model = model(slow)

      model.setWear(0.4f)
      model.setTvGlass(false)
      runCurrent()
      slow.letOneWriteThrough()
      runCurrent()
      model.setWear(0.9f)
      slow.letOneWriteThrough()
      runCurrent()

      assertEquals(0.9f, model.state.value.settings.wear)
    }

  private suspend fun TestScope.shelved() = shelf.addVideo(VideoRef.Kept("kept"), 7.minutes)

  private fun running() = ExportState.Running(TapeId("tape-0"), fraction = 0.3f, remaining = null)

  @Test
  fun state_accessLimited_showsChooseVideos() =
    test {
      library.access = LibraryAccess.Limited

      assertTrue(model().state.value.chooseVideosShown)
    }

  @Test
  fun state_accessFull_hidesChooseVideos() =
    test {
      assertFalse(model().state.value.chooseVideosShown)
    }

  @Test
  fun resume_accessBecomesLimited_showsChooseVideos() =
    test {
      val model = model()

      library.access = LibraryAccess.Limited
      model.refreshAccess()

      assertTrue(model.state.value.chooseVideosShown)
    }

  @Test
  fun chooseVideos_tapped_asksTheSystemToChooseMore() =
    test {
      SettingsAction.ChooseVideos.perform(model(), navigator, permission, effects)

      assertEquals(1, permission.chooseMores)
    }

  @Test
  fun clearShelf_confirmed_clearsRepository() =
    test {
      shelved()
      val model = model()

      SettingsAction.AskToClearShelf.perform(model, navigator, permission, effects)
      assertTrue(model.state.value.confirmingClear)
      SettingsAction.ConfirmClearShelf.perform(model, navigator, permission, effects)
      runCurrent()

      assertTrue(shelf.current.isEmpty())
      assertFalse(model.state.value.confirmingClear)
    }

  @Test
  fun clearShelf_screenClosedRightAfterConfirm_stillClears() =
    test {
      shelved()
      val model = model()

      model.askToClearShelf()
      model.clearShelf()
      model.viewModelScope.cancel()
      runCurrent()

      assertTrue(shelf.current.isEmpty())
    }

  @Test
  fun clearShelf_exportStartedWhileDialogOpen_doesNotClear() =
    test {
      shelved()
      val model = model()

      model.askToClearShelf()
      exports.current.value = running()
      runCurrent()
      model.clearShelf()
      runCurrent()

      assertEquals(1, shelf.current.size)
      assertFalse(model.state.value.confirmingClear)
    }

  @Test
  fun clearShelf_dismissed_keepsTapes() =
    test {
      shelved()
      val model = model()

      model.askToClearShelf()
      model.keepShelf()
      runCurrent()

      assertEquals(1, shelf.current.size)
      assertFalse(model.state.value.confirmingClear)
    }

  @Test
  fun state_shelfEmpty_hidesClearShelf() =
    test {
      assertFalse(model().state.value.shelfHasTapes)
    }

  @Test
  fun state_shelfWithATape_showsClearShelf() =
    test {
      shelved()

      assertTrue(model().state.value.shelfHasTapes)
    }

  @Test
  fun state_exportRunning_disablesClearShelf() =
    test {
      shelved()
      exports.current.value = running()

      assertTrue(model().state.value.exportRunning)
    }

  @Test
  fun clearShelf_whileExportRunning_doesNotOpenTheDialog() =
    test {
      shelved()
      exports.current.value = running()
      val model = model()

      model.askToClearShelf()

      assertFalse(model.state.value.confirmingClear)
    }

  @Test
  fun state_versionUnknown_hidesVersionRow() =
    test {
      assertNull(model().state.value.version)
    }

  @Test
  fun state_inADebugBuild_offersTheInternalSettings() =
    test {
      appInfo = FakeAppInfo(isDebugBuild = true)

      assertTrue(model().state.value.internalAvailable)
    }

  @Test
  fun state_inAReleaseBuild_doesNotOfferTheInternalSettings() =
    test {
      assertFalse(model().state.value.internalAvailable)
    }

  @Test
  fun state_versionKnown_showsIt() =
    test {
      appInfo = FakeAppInfo(AppVersion("1.2.3"))

      assertEquals(AppVersion("1.2.3"), model().state.value.version)
    }

  @Test
  fun showIntro_tapped_opensIntroAndKeepsIntroSeen() =
    test {
      repository.update { it.copy(introSeen = true) }
      val model = model()

      SettingsAction.ShowIntro.perform(model, navigator, permission, effects)
      runCurrent()

      assertEquals(listOf(ShelfRoute, IntroRoute()), backStack.toList())
      assertTrue(repository.settings.value.introSeen)
    }

  @Test
  fun state_whereTheIconCanChange_showsTheIconInUse() =
    test {
      appIcons = FakeAppIconSwitcher(showing = AppIcon.Stripes)

      assertEquals(AppIcon.Stripes, model().state.value.appIcon)
    }

  @Test
  fun state_whereTheIconCannotChange_hidesTheAppIconRow() =
    test {
      appIcons = FakeAppIconSwitcher(isSupported = false)

      assertNull(model().state.value.appIcon)
    }

  @Test
  fun refreshAppIcon_afterThePickerChangedIt_showsTheNewIcon() =
    test {
      val model = model()

      appIcons.showing = AppIcon.LateNight
      model.refreshAppIcon()
      runCurrent()

      assertEquals(AppIcon.LateNight, model.state.value.appIcon)
    }

  @Test
  fun appIcon_tapped_opensThePicker() =
    test {
      SettingsAction.ShowAppIcon.perform(model(), navigator, permission, effects)

      assertEquals(listOf(ShelfRoute, AppIconRoute), backStack.toList())
    }

  @Test
  fun licences_tapped_opensLicences() =
    test {
      SettingsAction.ShowLicences.perform(model(), navigator, permission, effects)

      assertEquals(listOf(ShelfRoute, LicencesRoute), backStack.toList())
    }

  @Test
  fun store_whereTheCardIsSold_showsTheStanding() =
    test {
      assertEquals(SettingsModel.StoreRowState(Standing()), model().state.value.store)
    }

  @Test
  fun store_whereNothingIsSold_isHidden() =
    test {
      membership = FakeMembershipRepository(storeOpen = false)

      assertNull(model().state.value.store)
    }

  @Test
  fun store_afterJoining_showsTheMemberAndTheDate() =
    test {
      val model = model()

      membership.arrive()
      runCurrent()

      assertEquals(
        Standing(hasCard = true, memberSince = FakeMembershipRepository.JoinDate),
        model.state.value.store
          ?.standing,
      )
    }

  @Test
  fun restore_restored_emitsRestored() =
    test {
      membership.restoreOutcome = FakeMembershipRepository.CardRestored
      val model = model()

      model.restore()
      runCurrent()

      assertEquals(listOf<SettingsModel.Event>(SettingsModel.Event.Restored), model.events.value.toList())
      assertNull(
        model.state.value.store
          ?.restore
          ?.notice,
      )
    }

  @Test
  fun restore_nothingToRestore_showsTheNoticeUntilItIsDismissed() =
    test {
      val model = model()

      model.restore()
      runCurrent()
      assertEquals(
        RestoreNotice.NothingToRestore,
        model.state.value.store
          ?.restore
          ?.notice,
      )

      model.dismissRestoreNotice()
      runCurrent()

      assertNull(
        model.state.value.store
          ?.restore
          ?.notice,
      )
    }

  @Test
  fun restore_failed_showsWhy() =
    test {
      membership.restoreOutcome = RestoreOutcome.Failed(BillingFailure.Network)
      val model = model()

      model.restore()
      runCurrent()

      assertEquals(
        RestoreNotice.Failed(BillingFailure.Network),
        model.state.value.store
          ?.restore
          ?.notice,
      )
    }

  @Test
  fun supportId_membershipHasAnAppUserId_isShown() =
    test {
      membership = FakeMembershipRepository(appUserId = AppUserId("\$RCAnonymousID:abc"))

      assertEquals(AppUserId("\$RCAnonymousID:abc"), model().state.value.supportId)
    }

  @Test
  fun crashReports_switchedOff_isStoredAndShown() =
    test {
      val model = model()
      assertEquals(true, model.state.value.crashReports)

      model.setCrashReports(false)
      runCurrent()

      assertEquals(false, crashReports.on.value)
      assertEquals(false, model.state.value.crashReports)
    }

  @Test
  fun crashReports_nothingIsSent_isHidden() =
    test {
      crashReports = FakeCrashReports(available = false)

      assertNull(model().state.value.crashReports)
    }

  @Test
  fun supportId_noAppUserId_isHidden() =
    test {
      membership = FakeMembershipRepository(storeOpen = false)

      assertNull(model().state.value.supportId)
    }

  @Test
  fun storeListing_appIsInAStore_isShown() =
    test {
      appInfo = FakeAppInfo(storeListing = PlayListing)

      assertEquals(PlayListing, model().state.value.storeListing)
    }

  @Test
  fun storeListing_appIsNotInAStore_isHidden() =
    test {
      assertNull(model().state.value.storeListing)
    }

  @Test
  fun rateApp_listed_opensTheListing() =
    test {
      appInfo = FakeAppInfo(storeListing = PlayListing)

      SettingsAction.RateApp.perform(model(), navigator, permission, effects)

      assertEquals(listOf<StoreListing>(PlayListing), effects.rated)
    }

  @Test
  fun rateApp_pendingListing_isPassedOn() =
    test {
      appInfo = FakeAppInfo(storeListing = StoreListing.Pending)

      SettingsAction.RateApp.perform(model(), navigator, permission, effects)

      assertEquals(listOf<StoreListing>(StoreListing.Pending), effects.rated)
    }

  @Test
  fun legalRows_tapped_openTheSitePages() =
    test {
      val model = model()

      SettingsAction.OpenPrivacyPolicy.perform(model, navigator, permission, effects)
      SettingsAction.OpenTerms.perform(model, navigator, permission, effects)

      assertEquals(
        listOf(Link("https://pocketvcr.com/privacy"), Link("https://pocketvcr.com/terms")),
        effects.opened,
      )
    }

  @Test
  fun supportIdAndDeletion_tapped_reachTheSystem() =
    test {
      val model = model()

      SettingsAction.CopySupportId.perform(model, navigator, permission, effects)
      SettingsAction.RequestDataDeletion.perform(model, navigator, permission, effects)

      assertEquals(1, effects.copies)
      assertEquals(1, effects.deletionRequests)
    }

  @Test
  fun state_whenOpened_doesNotAskTheStoreToRestore() =
    test {
      model()

      assertEquals(0, membership.restores)
    }

  @Test
  fun setUsageCounts_off_turnsTheSwitch_andCountsNoEventOfIt() =
    test {
      val model = model()
      assertEquals(true, model.state.value.usageCounts)

      model.setUsageCounts(false)
      runCurrent()

      assertFalse(usageCounts.on.value)
      assertEquals(false, model.state.value.usageCounts)
      assertTrue(analytics.events.isEmpty())
    }

  @Test
  fun usageCounts_whereNothingIsCounted_hasNoSwitch() =
    test {
      usageCounts = FakeUsageCounts(available = false)

      assertEquals(null, model().state.value.usageCounts)
    }

  @Test
  fun aSetting_changed_isCountedByItsKeyAndItsValueAsAToken() =
    test {
      val model = model()

      model.setTapeSpeed(TapeSpeed.EP)
      model.setTvGlass(false)
      model.setCrashReports(false)
      runCurrent()

      assertEquals(
        listOf(
          AnalyticsEvent.SettingChanged(SettingKey.DefaultSpeed, "ep"),
          AnalyticsEvent.SettingChanged(SettingKey.TvGlass, "off"),
          AnalyticsEvent.CrashReportsChanged(on = false),
        ),
        analytics.events,
      )
    }

  @Test
  fun wearBucket_isTheQuarterOfTheDial() {
    assertEquals(
      listOf("q1", "q1", "q2", "q3", "q4", "q4"),
      listOf(0f, 0.24f, 0.25f, 0.5f, 0.75f, 1f).map(::wearBucket),
    )
  }
}

/** Holds each write until it is let through, as a store on a slow disk would. */
private class GatedSettingsRepository(
  initial: AppSettings,
) : SettingsRepository {
  private val gate = Channel<Unit>(Channel.UNLIMITED)
  val writtenWear = mutableListOf<Float>()

  override val settings = MutableStateFlow(initial)

  override suspend fun stored(): AppSettings = settings.value

  override suspend fun update(block: (AppSettings) -> AppSettings) {
    gate.receive()
    val before = settings.value
    settings.update(block)
    if (settings.value.wear != before.wear) writtenWear += settings.value.wear
  }

  fun letOneWriteThrough() {
    gate.trySend(Unit)
  }
}

private val PlayListing =
  StoreListing.Listed(
    app = Link("market://details?id=com.pocketvcr"),
    web = Link("https://play.google.com/store/apps/details?id=com.pocketvcr"),
  )

private class FakeEffects : SettingsEffects {
  val opened = mutableListOf<Link>()
  val rated = mutableListOf<StoreListing>()
  var copies = 0
  var deletionRequests = 0

  override fun open(link: Link) {
    opened += link
  }

  override fun rate(listing: StoreListing) {
    rated += listing
  }

  override fun copySupportId() {
    copies++
  }

  override fun requestDataDeletion() {
    deletionRequests++
  }
}

private class FakePermission : VideoLibraryPermission {
  var chooseMores = 0

  override fun request() = Unit

  override fun chooseMore() {
    chooseMores++
  }

  override fun openSettings() = Unit
}
