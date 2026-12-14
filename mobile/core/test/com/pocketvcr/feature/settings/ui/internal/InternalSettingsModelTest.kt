package com.pocketvcr.feature.settings.ui.internal

import com.pocketvcr.core.data.analytics.FakeUsageCounts
import com.pocketvcr.core.data.config.FakeApiServer
import com.pocketvcr.core.data.config.FakeConfigContextSource
import com.pocketvcr.core.data.config.FakeRemoteConfigOverride
import com.pocketvcr.core.data.config.FakeRemoteConfigRepository
import com.pocketvcr.core.data.config.FakeStoreDisplayRepository
import com.pocketvcr.core.data.membership.FakeMembershipRepository
import com.pocketvcr.core.data.membership.FakeStandingOverride
import com.pocketvcr.core.data.settings.CrashReportsRepository
import com.pocketvcr.core.data.settings.FakeSettingsRepository
import com.pocketvcr.core.data.tape.FakeTapeRepository
import com.pocketvcr.core.data.tape.addVideo
import com.pocketvcr.core.domain.holiday.FakeHolidayTheme
import com.pocketvcr.core.model.analytics.AnalyticsStatus
import com.pocketvcr.core.model.app.AppPlatform
import com.pocketvcr.core.model.app.AppVersion
import com.pocketvcr.core.model.holiday.HolidaySeasonOverride
import com.pocketvcr.core.model.membership.ItemHolding
import com.pocketvcr.core.model.membership.Standing
import com.pocketvcr.core.model.membership.StandingPreset
import com.pocketvcr.core.model.settings.AppSettings
import com.pocketvcr.core.model.settings.DeckStyle
import com.pocketvcr.core.model.store.Pack
import com.pocketvcr.core.model.store.StoreItem
import com.pocketvcr.core.model.tape.TapeCase
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.app.FakeAppInfo
import com.pocketvcr.core.platform.billing.BillingEnvironment
import com.pocketvcr.core.platform.billing.FakeBillingEnvironmentChoice
import com.pocketvcr.core.platform.crash.FakeCrashReports
import com.pocketvcr.testing.ModelTest
import com.pocketvcr.testing.SetClock
import com.pocketvcr.testing.collected
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

private val Zone = TimeZone.UTC
private val Today = LocalDate(2026, 11, 15)
private val Member = Standing(hasCard = true, memberSince = LocalDate(2026, 3, 2))
private val Betamax = StoreItem.OfPack(Pack.Betamax)

class InternalSettingsModelTest : ModelTest() {
  private val settings = FakeSettingsRepository()
  private var membership = FakeMembershipRepository()
  private val override = FakeStandingOverride()
  private var appInfo = FakeAppInfo(isDebugBuild = true)
  private var billingEnvironment = FakeBillingEnvironmentChoice()
  private var crashReports = FakeCrashReports()
  private val usageCounts = FakeUsageCounts()

  private fun TestScope.copiedDiagnostics(): String {
    val model = model()
    val events = collected(model.events)
    model.copyDiagnostics()
    runCurrent()
    val copy = assertIs<InternalSettingsModel.Event.Copy>(events.single())
    assertEquals(InternalSettingsModel.Notice.DiagnosticsCopied, copy.notice)
    return copy.text
  }

  @Test
  fun copyAnalyticsId_withAnId_copiesIt() =
    test {
      usageCounts.status.value = AnalyticsStatus(id = "analytics-id")
      val model = model()
      val events = collected(model.events)

      model.copyAnalyticsId()
      runCurrent()

      assertEquals(
        listOf<InternalSettingsModel.Event>(
          InternalSettingsModel.Event.Copy("analytics-id", InternalSettingsModel.Notice.AnalyticsIdCopied),
        ),
        events,
      )
    }

  @Test
  fun copyAnalyticsId_withNoId_copiesNothing() =
    test {
      val model = model()
      val events = collected(model.events)

      model.copyAnalyticsId()
      runCurrent()

      assertEquals(emptyList(), events)
    }

  @Test
  fun holidaySeason_debugBuild_showsAndForcesTheSeason() =
    test {
      val model = model()
      assertEquals(HolidaySeasonOverride.Auto, model.state.value.holidaySeason)

      model.useHolidaySeason(HolidaySeasonOverride.InSeason)
      runCurrent()

      assertEquals(HolidaySeasonOverride.InSeason, holidayTheme.override.value)
      assertEquals(HolidaySeasonOverride.InSeason, model.state.value.holidaySeason)
    }

  @Test
  fun holidaySeason_releaseBuild_isHiddenAndIgnored() =
    test {
      appInfo = FakeAppInfo(isDebugBuild = false)
      val model = model()

      model.useHolidaySeason(HolidaySeasonOverride.InSeason)
      runCurrent()

      assertNull(model.state.value.holidaySeason)
      assertEquals(HolidaySeasonOverride.Auto, holidayTheme.override.value)
    }

  @Test
  fun debugBuild_releaseBuild_isFalse() =
    test {
      appInfo = FakeAppInfo(isDebugBuild = false)

      assertFalse(model().state.value.debugBuild)
    }

  private val tapes = FakeTapeRepository()
  private val holidayTheme = FakeHolidayTheme()

  private fun TestScope.model() =
    InternalSettingsModel(
      settings,
      membership,
      override,
      appInfo,
      SetClock(Today.atStartOfDayIn(Zone)),
      { Zone },
      FakeRemoteConfigOverride(),
      FakeStoreDisplayRepository(),
      FakeRemoteConfigRepository(),
      FakeApiServer(),
      FakeConfigContextSource(),
      billingEnvironment,
      CrashReportsRepository(crashReports),
      usageCounts,
      tapes,
      holidayTheme,
    ).also { runCurrent() }

  @Test
  fun putEveryTapeIn_theCase_casesEveryTapeAndKeepsItsLabel() =
    test {
      val tape = tapes.addVideo(VideoRef.Kept("kept"), 1.minutes)
      tapes.rename(tape.id, "Holiday")
      val model = model()

      model.putEveryTapeIn(TapeCase.Clamshell)
      runCurrent()

      val stored = tapes.current.single()
      assertEquals(TapeCase.Clamshell, stored.case)
      assertEquals("Holiday", stored.name)
      assertEquals(tape.sleeve, stored.sleeve)
    }

  @Test
  fun setTestStore_off_choosesThePlatformsStore() =
    test {
      val model = model()

      model.setTestStore(false)
      runCurrent()

      assertEquals(BillingEnvironment.Platform, billingEnvironment.environment.value)
      assertEquals(BillingEnvironment.Platform, model.state.value.billingEnvironment)
    }

  @Test
  fun state_whereTheEnvironmentCannotBeChosen_hasNoBillingEnvironment() =
    test {
      billingEnvironment = FakeBillingEnvironmentChoice(available = false)

      assertNull(model().state.value.billingEnvironment)
    }

  @Test
  fun state_withNoOverride_showsTheStoresStandingAndIsNotOverriding() =
    test {
      membership = FakeMembershipRepository(Member)

      val state = model().state.value

      assertEquals(Member, state.standing)
      assertFalse(state.overriding)
    }

  @Test
  fun setOverriding_on_startsFromTheStoresStanding() =
    test {
      membership = FakeMembershipRepository(Member)
      val model = model()

      model.setOverriding(true)
      runCurrent()

      assertEquals(Member, override.standing.value)
      assertTrue(model.state.value.overriding)
    }

  @Test
  fun setOverriding_off_dropsTheOverride() =
    test {
      override.set(Member)
      val model = model()

      model.setOverriding(false)
      runCurrent()

      assertNull(override.standing.value)
      assertFalse(model.state.value.overriding)
    }

  @Test
  fun usePreset_owner_forcesAStandingThatOwnsTheStoreFromToday() =
    test {
      model().usePreset(StandingPreset.Owner)

      val forced = checkNotNull(override.standing.value)
      assertTrue(forced.ownership.ownsTheStore)
      assertEquals(Today, forced.memberSince)
    }

  @Test
  fun setHolding_withNoOverride_changesOneItemOfTheStoresStanding() =
    test {
      membership = FakeMembershipRepository(Member)

      model().setHolding(Betamax, ItemHolding.Owned)

      assertEquals(setOf(StoreItem.Card, Betamax), override.standing.value?.items)
    }

  @Test
  fun setHolding_onHold_holdsTheItem() =
    test {
      model().setHolding(StoreItem.Card, ItemHolding.OnHold)

      assertEquals(setOf<StoreItem>(StoreItem.Card), override.standing.value?.holds)
    }

  @Test
  fun resetSettings_putsBackTheDefaultsAndKeepsWhatWasSeen() =
    test {
      settings.update {
        it.copy(autoPlay = false, deckStyle = DeckStyle.Combo, introSeen = true, recordedDatesRead = true)
      }
      val model = model()
      val events = collected(model.events)

      model.resetSettings()
      runCurrent()

      assertEquals(AppSettings(introSeen = true, recordedDatesRead = true), settings.settings.value)
      assertEquals(
        listOf<InternalSettingsModel.Event>(
          InternalSettingsModel.Event.Done(InternalSettingsModel.Notice.SettingsReset),
        ),
        events,
      )
    }

  @Test
  fun crashReportsInDebugBuilds_switchedOn_isShown() =
    test {
      val model = model()
      assertEquals(false, model.state.value.crashReportsInDebugBuilds)

      model.setCrashReportsInDebugBuilds(true)
      runCurrent()

      assertEquals(true, model.state.value.crashReportsInDebugBuilds)
    }

  @Test
  fun crashReportsInDebugBuilds_releaseBuild_isHidden() =
    test {
      appInfo = FakeAppInfo(isDebugBuild = false)

      assertNull(model().state.value.crashReportsInDebugBuilds)
    }

  @Test
  fun sendTestEvent_whileSending_saysItWasSent() =
    test {
      crashReports = FakeCrashReports(inDebugBuilds = true)
      val model = model()
      val events = collected(model.events)

      model.sendTestEvent()
      runCurrent()

      assertEquals(1, crashReports.testEvents)
      assertEquals(
        listOf<InternalSettingsModel.Event>(
          InternalSettingsModel.Event.Done(InternalSettingsModel.Notice.TestEventSent),
        ),
        events,
      )
    }

  @Test
  fun sendTestEvent_notSendingFromThisBuild_saysReportsAreOff() =
    test {
      val model = model()
      val events = collected(model.events)

      model.sendTestEvent()
      runCurrent()

      assertEquals(
        listOf<InternalSettingsModel.Event>(
          InternalSettingsModel.Event.Done(InternalSettingsModel.Notice.CrashReportsOff),
        ),
        events,
      )
    }

  @Test
  fun replayFirstLaunch_forgetsTheIntroAndNothingElse() =
    test {
      settings.update { it.copy(autoPlay = false, introSeen = true) }
      val model = model()
      val events = collected(model.events)

      model.replayFirstLaunch()
      runCurrent()

      assertEquals(AppSettings(autoPlay = false, introSeen = false), settings.settings.value)
      assertEquals(
        listOf<InternalSettingsModel.Event>(
          InternalSettingsModel.Event.Done(InternalSettingsModel.Notice.FirstLaunchReplays),
        ),
        events,
      )
    }

  @Test
  fun diagnostics_withAnOverride_listsTheBuildTheStandingAndTheOverride() =
    test {
      appInfo = FakeAppInfo(AppVersion("1.2.3"), AppPlatform.Ios, isDebugBuild = true)
      membership = FakeMembershipRepository(Member, storeOpen = false)
      override.set(Standing(holds = setOf(Betamax)))

      assertEquals(
        """
        version: 1.2.3
        platform: Ios
        debug build: true
        store open: false
        standing: owned=[membership_card] holds=[] memberSince=2026-03-02
        override: owned=[] holds=[format_betamax] memberSince=none
        """.trimIndent(),
        copiedDiagnostics(),
      )
    }

  @Test
  fun diagnostics_withNoVersionAndNoOverride_saysNone() =
    test {
      val lines = copiedDiagnostics().lines()

      assertEquals("version: none", lines.first())
      assertEquals("override: none", lines.last())
    }
}
