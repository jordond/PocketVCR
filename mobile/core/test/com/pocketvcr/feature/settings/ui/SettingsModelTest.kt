package com.pocketvcr.feature.settings.ui

import androidx.lifecycle.viewModelScope
import com.pocketvcr.core.data.analytics.FakeAnalytics
import com.pocketvcr.core.data.analytics.FakeUsageCounts
import com.pocketvcr.core.data.analytics.NoAnalytics
import com.pocketvcr.core.data.membership.FakeMembershipRepository
import com.pocketvcr.core.data.settings.CrashReportsRepository
import com.pocketvcr.core.data.settings.FakeSettingsRepository
import com.pocketvcr.core.data.settings.SettingsRepository
import com.pocketvcr.core.data.tape.FakeTapeRepository
import com.pocketvcr.core.data.tape.addVideo
import com.pocketvcr.core.domain.export.FakeExportSession
import com.pocketvcr.core.domain.holiday.FakeHolidayTheme
import com.pocketvcr.core.domain.library.DefaultLibraryGrant
import com.pocketvcr.core.domain.membership.RestoreController
import com.pocketvcr.core.model.analytics.AnalyticsEvent
import com.pocketvcr.core.model.analytics.LegalPage
import com.pocketvcr.core.model.analytics.SettingKey
import com.pocketvcr.core.model.analytics.StoreDoor
import com.pocketvcr.core.model.app.AppVersion
import com.pocketvcr.core.model.appicon.AppIcon
import com.pocketvcr.core.model.export.ExportState
import com.pocketvcr.core.model.library.LibraryAccess
import com.pocketvcr.core.model.look.TapeSpeed
import com.pocketvcr.core.model.membership.RestoreNotice
import com.pocketvcr.core.model.membership.RestoreOutcome
import com.pocketvcr.core.model.membership.Standing
import com.pocketvcr.core.model.settings.AppSettings
import com.pocketvcr.core.model.store.AppUserId
import com.pocketvcr.core.model.store.BillingFailure
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.app.AppListing
import com.pocketvcr.core.platform.app.ExternalLink
import com.pocketvcr.core.platform.app.FakeAppInfo
import com.pocketvcr.core.platform.appicon.FakeAppIconSwitcher
import com.pocketvcr.core.platform.crash.FakeCrashReports
import com.pocketvcr.core.platform.haptics.FakeHaptics
import com.pocketvcr.core.platform.library.FakeVideoLibrary
import com.pocketvcr.core.platform.sound.FakeSoundEffects
import com.pocketvcr.testing.ModelTest
import com.pocketvcr.testing.collected
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

private val Stored = AppSettings(autoPlay = false, tapeSpeed = TapeSpeed.LP, wear = 0.2f)

class SettingsModelTest : ModelTest() {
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
  private val holidayTheme = FakeHolidayTheme()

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
      RestoreController(membership, NoAnalytics),
      CrashReportsRepository(crashReports),
      usageCounts,
      analytics,
      backgroundScope,
      holidayTheme,
    ).also { runCurrent() }

  @Test
  fun holiday_outOfSeason_hidesTheGroup() =
    test {
      assertNull(model().state.value.holiday)
    }

  @Test
  fun holiday_inSeason_showsTheSwitchAsTheThemeIs() =
    test {
      holidayTheme.season.value = 2026
      holidayTheme.shown.value = true
      val model = model()

      assertEquals(SettingsModel.HolidayRow(on = true), model.state.value.holiday)

      holidayTheme.season.value = null
      runCurrent()

      assertNull(model.state.value.holiday)
    }

  @Test
  fun setHolidayTheme_off_turnsTheThemeOff() =
    test {
      holidayTheme.season.value = 2026
      holidayTheme.shown.value = true
      val model = model()

      model.setHolidayTheme(false)
      runCurrent()

      assertEquals(SettingsModel.HolidayRow(on = false), model.state.value.holiday)
    }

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
  fun setWear_lastValueOfAFastDrag_isStoredEvenAsTheScreenCloses() =
    test {
      val slow = GatedSettingsRepository(Stored)
      val model = model(slow)

      model.setWear(0.4f)
      runCurrent()
      slow.letOneWriteThrough()
      model.setWear(0.7f)
      model.viewModelScope.cancel()
      runCurrent()
      slow.letOneWriteThrough()
      runCurrent()

      assertEquals(0.7f, slow.settings.value.wear)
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
  fun clearShelf_confirmed_clearsRepository() =
    test {
      shelved()
      val model = model()

      model.askToClearShelf()
      assertTrue(model.state.value.confirmingClear)
      model.clearShelf()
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
      val events = collected(model.events)

      model.showIntro()
      runCurrent()

      assertEquals(listOf<SettingsModel.Event>(SettingsModel.Event.ShowIntro), events)
      assertTrue(repository.settings.value.introSeen)
    }

  @Test
  fun showIntro_tapped_countsTheReplay() =
    test {
      model().showIntro()

      assertEquals(listOf<AnalyticsEvent>(AnalyticsEvent.IntroReplayed), analytics.events)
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
  fun licences_tapped_opensLicencesAndCountsIt() =
    test {
      val model = model()
      val events = collected(model.events)

      model.showLicences()
      runCurrent()

      assertEquals(listOf<SettingsModel.Event>(SettingsModel.Event.ShowLicences), events)
      assertEquals(listOf<AnalyticsEvent>(AnalyticsEvent.LicencesOpened), analytics.events)
    }

  @Test
  fun openStore_tapped_opensTheStoreAndCountsTheDoor() =
    test {
      val model = model()
      val events = collected(model.events)

      model.openStore()
      runCurrent()

      assertEquals(listOf<SettingsModel.Event>(SettingsModel.Event.OpenStore), events)
      assertEquals(listOf<AnalyticsEvent>(AnalyticsEvent.StoreOpened(StoreDoor.Settings)), analytics.events)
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
  fun appListing_appIsInAStore_isShown() =
    test {
      appInfo = FakeAppInfo(appListing = PlayListing)

      assertEquals(PlayListing, model().state.value.appListing)
    }

  @Test
  fun appListing_appIsNotInAStore_isHidden() =
    test {
      assertNull(model().state.value.appListing)
    }

  @Test
  fun rateApp_listed_opensTheListing() =
    test {
      appInfo = FakeAppInfo(appListing = PlayListing)
      val model = model()
      val events = collected(model.events)

      model.rateApp()
      runCurrent()

      assertEquals(listOf<SettingsModel.Event>(SettingsModel.Event.Rate(PlayListing)), events)
      assertEquals(listOf<AnalyticsEvent>(AnalyticsEvent.RateAppTapped), analytics.events)
    }

  @Test
  fun rateApp_pendingListing_isPassedOn() =
    test {
      appInfo = FakeAppInfo(appListing = AppListing.Pending)
      val model = model()
      val events = collected(model.events)

      model.rateApp()
      runCurrent()

      assertEquals(listOf<SettingsModel.Event>(SettingsModel.Event.Rate(AppListing.Pending)), events)
    }

  @Test
  fun rateApp_notInAStore_countsButOpensNothing() =
    test {
      val model = model()
      val events = collected(model.events)

      model.rateApp()
      runCurrent()

      assertEquals(emptyList(), events)
      assertEquals(listOf<AnalyticsEvent>(AnalyticsEvent.RateAppTapped), analytics.events)
    }

  @Test
  fun sourceCodeRow_tapped_opensTheRepository() =
    test {
      val model = model()
      val events = collected(model.events)

      model.openSourceCode()
      runCurrent()

      assertEquals(
        listOf<SettingsModel.Event>(SettingsModel.Event.Open(ExternalLink("https://github.com/jordond/PocketVCR"))),
        events,
      )
    }

  @Test
  fun legalRows_tapped_openTheSitePages() =
    test {
      val model = model()
      val events = collected(model.events)

      model.openPrivacyPolicy()
      model.openTerms()
      runCurrent()

      assertEquals(
        listOf<SettingsModel.Event>(
          SettingsModel.Event.Open(ExternalLink("https://pocketvcr.com/privacy")),
          SettingsModel.Event.Open(ExternalLink("https://pocketvcr.com/terms")),
        ),
        events,
      )
      assertEquals(
        listOf<AnalyticsEvent>(
          AnalyticsEvent.LegalOpened(LegalPage.Privacy),
          AnalyticsEvent.LegalOpened(LegalPage.Terms),
        ),
        analytics.events,
      )
    }

  @Test
  fun supportIdAndDeletion_tapped_reachTheSystemWithTheId() =
    test {
      membership = FakeMembershipRepository(appUserId = SupportId)
      val model = model()
      val events = collected(model.events)

      model.copySupportId()
      model.requestDataDeletion()
      runCurrent()

      assertEquals(
        listOf(SettingsModel.Event.CopySupportId(SupportId), SettingsModel.Event.RequestDataDeletion(SupportId)),
        events,
      )
      assertEquals(
        listOf(AnalyticsEvent.SupportIdCopied, AnalyticsEvent.DeletionRequestStarted),
        analytics.events,
      )
    }

  @Test
  fun supportIdAndDeletion_noId_copiesNothingAndAsksWithoutOne() =
    test {
      val model = model()
      val events = collected(model.events)

      model.copySupportId()
      model.requestDataDeletion()
      runCurrent()

      assertEquals(listOf<SettingsModel.Event>(SettingsModel.Event.RequestDataDeletion(null)), events)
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

// Holds each write until it is let through, as a store on a slow disk would.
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
  AppListing.Listed(
    app = ExternalLink("market://details?id=com.pocketvcr"),
    web = ExternalLink("https://play.google.com/store/apps/details?id=com.pocketvcr"),
  )

private val SupportId = AppUserId("support-id")
