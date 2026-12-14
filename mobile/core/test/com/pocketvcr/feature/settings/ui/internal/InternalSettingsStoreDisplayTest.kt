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
import com.pocketvcr.core.domain.holiday.FakeHolidayTheme
import com.pocketvcr.core.model.app.ServerAddress
import com.pocketvcr.core.model.config.ConfigSync
import com.pocketvcr.core.model.config.DisplayFacts
import com.pocketvcr.core.model.config.InstallId
import com.pocketvcr.core.model.config.Placement
import com.pocketvcr.core.model.config.PlacementShown
import com.pocketvcr.core.model.config.PromoId
import com.pocketvcr.core.model.config.PromoTag
import com.pocketvcr.core.model.config.RemoteConfig
import com.pocketvcr.core.model.config.StoreDisplayState
import com.pocketvcr.core.model.config.StoreTarget
import com.pocketvcr.core.model.config.SyncOutcome
import com.pocketvcr.core.model.config.shown
import com.pocketvcr.core.model.membership.Standing
import com.pocketvcr.core.model.store.Ownership
import com.pocketvcr.core.model.store.Pack
import com.pocketvcr.core.platform.app.FakeAppInfo
import com.pocketvcr.core.platform.billing.FakeBillingEnvironmentChoice
import com.pocketvcr.core.platform.crash.FakeCrashReports
import com.pocketvcr.testing.ModelTest
import com.pocketvcr.testing.SetClock
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.time.Instant

private val Member = Standing(hasCard = true)
private val Now = Instant.parse("2026-12-01T12:00:00Z")

class InternalSettingsStoreDisplayTest : ModelTest() {
  private var membership = FakeMembershipRepository()
  private var displayOverride = FakeRemoteConfigOverride()
  private val display = FakeStoreDisplayRepository(StoreDisplayState(dismissed = setOf(PromoId("put-away"))))
  private val remoteConfig = FakeRemoteConfigRepository()
  private var server = FakeApiServer()
  private val contexts = FakeConfigContextSource()

  private fun TestScope.model() =
    InternalSettingsModel(
      FakeSettingsRepository(),
      membership,
      FakeStandingOverride(),
      FakeAppInfo(isDebugBuild = displayOverride.available),
      SetClock(Now),
      { TimeZone.UTC },
      displayOverride,
      display,
      remoteConfig,
      server,
      contexts,
      FakeBillingEnvironmentChoice(),
      CrashReportsRepository(FakeCrashReports()),
      FakeUsageCounts(),
      FakeTapeRepository(),
      FakeHolidayTheme(),
    ).also { runCurrent() }

  private fun RemoteConfig?.shown(
    placement: Placement,
    standing: Standing,
  ): PlacementShown? =
    assertNotNull(this).store.shown(placement, DisplayFacts(true, standing, membership.stocked, Now, emptySet()))

  @Test
  fun state_withNoWayToOverride_hasNoStoreDisplayGroup() =
    test {
      displayOverride = FakeRemoteConfigOverride(available = false)

      val model = model()
      model.useStoreDisplay(StoreDisplayPreset.EverythingOff)

      assertNull(model.state.value.storeDisplay)
      assertNull(displayOverride.config.value)
    }

  @Test
  fun state_withNoOverride_isOnTheDefault() =
    test {
      assertEquals(StoreDisplayPreset.Default, model().state.value.storeDisplay)
    }

  @Test
  fun packFlyer_putsANewPromoForASoldPackOnTheFlyerAndTheButton() =
    test {
      val model = model()

      model.useStoreDisplay(StoreDisplayPreset.PackFlyer)

      val config = displayOverride.config.value
      val flyer = assertIs<PlacementShown.Promoted>(config.shown(Placement.ShelfFlyer, Standing()))
      val target = assertIs<StoreTarget.OfPack>(flyer.target)
      assertEquals(PromoTag.New, flyer.tag)
      assertEquals(false, target.pack.included)
      assertEquals(flyer, config.shown(Placement.ShelfButton, Standing()))
      assertEquals(StoreDisplayPreset.PackFlyer, model.state.value.storeDisplay)
    }

  @Test
  fun packFlyer_whenThePackIsOwned_isForOneThatIsNot() =
    test {
      val owner = Standing(ownership = Ownership(packs = setOf(Pack.RecRoom)))
      membership = FakeMembershipRepository(owner)

      model().useStoreDisplay(StoreDisplayPreset.PackFlyer)

      val flyer = assertIs<PlacementShown.Promoted>(displayOverride.config.value.shown(Placement.ShelfFlyer, owner))
      assertIs<StoreTarget.OfPack>(flyer.target)
    }

  @Test
  fun copyOffer_offersOwnTheStoreToAMemberAndLeavesTheGuestTheCard() =
    test {
      model().useStoreDisplay(StoreDisplayPreset.CopyOfferOwnTheStore)

      val config = displayOverride.config.value
      assertEquals(StoreTarget.OwnTheStore, config.shown(Placement.CopyReady, Member)?.target)
      assertEquals(PlacementShown.BuiltIn(StoreTarget.Card), config.shown(Placement.CopyReady, Standing()))
    }

  @Test
  fun everythingOff_showsNothingAnywhere() =
    test {
      model().useStoreDisplay(StoreDisplayPreset.EverythingOff)

      val config = displayOverride.config.value
      Placement.entries.forEach { placement -> assertNull(config.shown(placement, Standing())) }
    }

  @Test
  fun default_afterAnother_dropsTheOverride() =
    test {
      val model = model()
      model.useStoreDisplay(StoreDisplayPreset.EverythingOff)

      model.useStoreDisplay(StoreDisplayPreset.Default)

      assertNull(displayOverride.config.value)
      assertEquals(StoreDisplayPreset.Default, model.state.value.storeDisplay)
    }

  @Test
  fun state_openedAgain_findsThePresetInForce() =
    test {
      model().useStoreDisplay(StoreDisplayPreset.CopyOfferOwnTheStore)

      assertEquals(StoreDisplayPreset.CopyOfferOwnTheStore, model().state.value.storeDisplay)
    }

  @Test
  fun forgetFlyers_forgetsThePutAwayOnesAndSaysSo() =
    test {
      val model = model()
      val events = mutableListOf<InternalSettingsModel.Event>()
      backgroundScope.launch { model.events.collect { events += it } }
      runCurrent()

      model.forgetFlyers()
      runCurrent()

      assertEquals(StoreDisplayState(), display.state.value)
      assertEquals(
        listOf<InternalSettingsModel.Event>(
          InternalSettingsModel.Event.Done(InternalSettingsModel.Notice.FlyersForgotten),
        ),
        events,
      )
    }

  @Test
  fun server_inAReleaseBuild_isNotShown() =
    test {
      server = FakeApiServer(available = false)

      val model = model()
      model.chooseServer("https://worker.example.com")
      runCurrent()

      assertNull(model.state.value.server)
      assertEquals(emptyList(), remoteConfig.serversUsed)
      assertEquals(0, contexts.reads)
    }

  @Test
  fun server_showsTheLastAnswerIndentedAndWhen() =
    test {
      remoteConfig.sync.value =
        ConfigSync(Instant.parse("2026-11-21T09:05:00Z"), """{"schema":1}""", SyncOutcome.NotModified)

      val shown = assertNotNull(model().state.value.server)

      assertEquals("2026-11-21 09:05", shown.syncedAt)
      assertEquals(SyncOutcome.NotModified, shown.last)
      assertEquals("{\n    \"schema\": 1\n}", shown.document)
      assertNull(shown.chosen)
    }

  @Test
  fun server_withNothingFetched_hasNoDocument() =
    test {
      val shown = assertNotNull(model().state.value.server)

      assertNull(shown.document)
      assertNull(shown.syncedAt)
    }

  @Test
  fun fetchNow_refreshes() =
    test {
      val model = model()

      model.fetchNow()
      runCurrent()

      assertEquals(1, remoteConfig.refreshes)
    }

  @Test
  fun chooseServer_anAddress_isUsed() =
    test {
      val model = model()

      model.chooseServer(" https://worker.example.com/ ")
      runCurrent()

      assertEquals(listOf(ServerAddress.parse("https://worker.example.com")), remoteConfig.serversUsed)
    }

  @Test
  fun chooseServer_production_isUsed() =
    test {
      val model = model()

      model.chooseServer(null)
      runCurrent()

      assertEquals(listOf<ServerAddress?>(null), remoteConfig.serversUsed)
    }

  @Test
  fun chooseServer_textThatIsNotAnAddress_isRefusedAndSaidSo() =
    test {
      val model = model()
      val events = mutableListOf<InternalSettingsModel.Event>()
      backgroundScope.launch { model.events.collect { events += it } }
      runCurrent()

      model.chooseServer("worker.example.com")
      runCurrent()

      assertEquals(emptyList(), remoteConfig.serversUsed)
      assertEquals(
        listOf<InternalSettingsModel.Event>(
          InternalSettingsModel.Event.Done(InternalSettingsModel.Notice.ServerNotAnAddress),
        ),
        events,
      )
    }

  @Test
  fun server_showsTheChosenAddress() =
    test {
      val local = ServerAddress.parse("https://worker.example.com")
      server.choose(local)

      assertEquals(
        local,
        model()
          .state.value.server
          ?.chosen,
      )
    }

  @Test
  fun server_showsTheInstallIdTheFetchIsSentWith() =
    test {
      assertEquals(
        InstallIdRead.Read(InstallId("install-1")),
        model()
          .state.value.server
          ?.installId,
      )
    }

  @Test
  fun server_whenTheInstallIdCannotBeRead_saysSoAndShowsTheRest() =
    test {
      contexts.failure = IllegalStateException("unreadable")

      val shown = assertNotNull(model().state.value.server)

      assertEquals(InstallIdRead.Failed, shown.installId)
    }
}
