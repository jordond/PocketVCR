package com.pocketvcr.feature.settings.ui.internal

import com.pocketvcr.core.domain.config.DisplayFacts
import com.pocketvcr.core.domain.config.FakeRemoteConfigOverride
import com.pocketvcr.core.domain.config.FakeStoreDisplayRepository
import com.pocketvcr.core.domain.config.Placement
import com.pocketvcr.core.domain.config.PromoId
import com.pocketvcr.core.domain.config.PromoTag
import com.pocketvcr.core.domain.config.RemoteConfig
import com.pocketvcr.core.domain.config.Shown
import com.pocketvcr.core.domain.config.StoreDisplayState
import com.pocketvcr.core.domain.config.StoreTarget
import com.pocketvcr.core.domain.config.shown
import com.pocketvcr.core.domain.membership.FakeMembershipRepository
import com.pocketvcr.core.domain.membership.FakeStandingOverride
import com.pocketvcr.core.domain.membership.Standing
import com.pocketvcr.core.domain.settings.FakeSettingsRepository
import com.pocketvcr.core.domain.store.Ownership
import com.pocketvcr.core.domain.store.Pack
import com.pocketvcr.core.platform.app.FakeAppInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.TimeZone
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.time.Clock
import kotlin.time.Instant

private val Member = Standing(hasCard = true)
private val Now = Instant.parse("2026-12-01T12:00:00Z")

private object DecemberClock : Clock {
  override fun now(): Instant = Now
}

/** The store display group of the internal settings (screens.md section 10j). */
@OptIn(ExperimentalCoroutinesApi::class)
class InternalSettingsStoreDisplayTest {
  private val dispatcher = StandardTestDispatcher()
  private var membership = FakeMembershipRepository()
  private var displayOverride = FakeRemoteConfigOverride()
  private val display = FakeStoreDisplayRepository(StoreDisplayState(dismissed = setOf(PromoId("put-away"))))

  @BeforeTest
  fun setUp() = Dispatchers.setMain(dispatcher)

  @AfterTest
  fun tearDown() = Dispatchers.resetMain()

  private fun test(body: suspend TestScope.() -> Unit) = runTest(dispatcher) { body() }

  private fun TestScope.model() =
    InternalSettingsModel(
      FakeSettingsRepository(),
      membership,
      FakeStandingOverride(),
      FakeAppInfo(isDebugBuild = displayOverride.available),
      DecemberClock,
      { TimeZone.UTC },
      displayOverride,
      display,
    ).also { runCurrent() }

  private fun RemoteConfig?.shown(
    placement: Placement,
    standing: Standing,
  ): Shown? =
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
      val flyer = assertIs<Shown.Promoted>(config.shown(Placement.ShelfFlyer, Standing()))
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

      val flyer = assertIs<Shown.Promoted>(displayOverride.config.value.shown(Placement.ShelfFlyer, owner))
      assertIs<StoreTarget.OfPack>(flyer.target)
    }

  @Test
  fun copyOffer_offersOwnTheStoreToAMemberAndLeavesTheGuestTheCard() =
    test {
      model().useStoreDisplay(StoreDisplayPreset.CopyOfferOwnTheStore)

      val config = displayOverride.config.value
      assertEquals(StoreTarget.OwnTheStore, config.shown(Placement.CopyReady, Member)?.target)
      assertEquals(Shown.BuiltIn(StoreTarget.Card), config.shown(Placement.CopyReady, Standing()))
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
}
