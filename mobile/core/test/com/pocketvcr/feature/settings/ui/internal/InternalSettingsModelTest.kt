package com.pocketvcr.feature.settings.ui.internal

import com.pocketvcr.core.domain.analytics.FakeUsageCounts
import com.pocketvcr.core.domain.app.AppPlatform
import com.pocketvcr.core.domain.app.AppVersion
import com.pocketvcr.core.domain.config.FakeConfigContextSource
import com.pocketvcr.core.domain.config.FakeConfigServer
import com.pocketvcr.core.domain.config.FakeRemoteConfigOverride
import com.pocketvcr.core.domain.config.FakeRemoteConfigRepository
import com.pocketvcr.core.domain.config.FakeStoreDisplayRepository
import com.pocketvcr.core.domain.membership.FakeMembershipRepository
import com.pocketvcr.core.domain.membership.FakeStandingOverride
import com.pocketvcr.core.domain.membership.ItemHolding
import com.pocketvcr.core.domain.membership.Standing
import com.pocketvcr.core.domain.membership.StandingPreset
import com.pocketvcr.core.domain.settings.AppSettings
import com.pocketvcr.core.domain.settings.DeckStyle
import com.pocketvcr.core.domain.settings.FakeSettingsRepository
import com.pocketvcr.core.domain.store.Pack
import com.pocketvcr.core.domain.store.StoreItem
import com.pocketvcr.core.platform.app.FakeAppInfo
import com.pocketvcr.core.platform.billing.BillingStore
import com.pocketvcr.core.platform.billing.FakeBillingStoreChoice
import com.pocketvcr.core.platform.crash.FakeCrashReports
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Instant

private val Zone = TimeZone.UTC
private val Today = LocalDate(2026, 11, 15)
private val Member = Standing(hasCard = true, memberSince = LocalDate(2026, 3, 2))
private val Betamax = StoreItem.OfPack(Pack.Betamax)

private object FixedClock : Clock {
  override fun now(): Instant = Today.atStartOfDayIn(Zone)
}

@OptIn(ExperimentalCoroutinesApi::class)
class InternalSettingsModelTest {
  private val dispatcher = StandardTestDispatcher()
  private val settings = FakeSettingsRepository()
  private var membership = FakeMembershipRepository()
  private val override = FakeStandingOverride()
  private var appInfo = FakeAppInfo(isDebugBuild = true)
  private var billingStore = FakeBillingStoreChoice()
  private var crashReports = FakeCrashReports()
  private val usageCounts = FakeUsageCounts()

  @BeforeTest
  fun setUp() = Dispatchers.setMain(dispatcher)

  @AfterTest
  fun tearDown() = Dispatchers.resetMain()

  private fun test(body: suspend TestScope.() -> Unit) = runTest(dispatcher) { body() }

  private fun TestScope.model() =
    InternalSettingsModel(
      settings,
      membership,
      override,
      appInfo,
      FixedClock,
      { Zone },
      FakeRemoteConfigOverride(),
      FakeStoreDisplayRepository(),
      FakeRemoteConfigRepository(),
      FakeConfigServer(),
      FakeConfigContextSource(),
      billingStore,
      crashReports,
      usageCounts,
    ).also { runCurrent() }

  private fun TestScope.eventsOf(model: InternalSettingsModel): List<InternalSettingsModel.Event> {
    val events = mutableListOf<InternalSettingsModel.Event>()
    backgroundScope.launch { model.events.collect { events += it } }
    return events
  }

  @Test
  fun setTestStore_off_choosesThePlatformsStore() =
    test {
      val model = model()

      model.setTestStore(false)
      runCurrent()

      assertEquals(BillingStore.Platform, billingStore.store.value)
      assertEquals(BillingStore.Platform, model.state.value.billingStore)
    }

  @Test
  fun state_whereTheStoreCannotBeChosen_hasNoBillingStore() =
    test {
      billingStore = FakeBillingStoreChoice(available = false)

      assertNull(model().state.value.billingStore)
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
      val events = eventsOf(model)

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
      val events = eventsOf(model)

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
      val events = eventsOf(model)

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
      val events = eventsOf(model)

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
        model().diagnostics(),
      )
    }

  @Test
  fun diagnostics_withNoVersionAndNoOverride_saysNone() =
    test {
      val lines = model().diagnostics().lines()

      assertEquals("version: none", lines.first())
      assertEquals("override: none", lines.last())
    }
}
