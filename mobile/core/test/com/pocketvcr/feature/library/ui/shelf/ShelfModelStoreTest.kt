package com.pocketvcr.feature.library.ui.shelf

import com.pocketvcr.core.data.config.StoreDisplayRepository
import com.pocketvcr.core.data.membership.FakeMembershipRepository
import com.pocketvcr.core.model.analytics.AnalyticsEvent
import com.pocketvcr.core.model.config.Audience
import com.pocketvcr.core.model.config.Placement
import com.pocketvcr.core.model.config.PlacementConfig
import com.pocketvcr.core.model.config.Promo
import com.pocketvcr.core.model.config.PromoId
import com.pocketvcr.core.model.config.PromoTag
import com.pocketvcr.core.model.config.RemoteConfig
import com.pocketvcr.core.model.config.StoreDisplay
import com.pocketvcr.core.model.config.StoreDisplayState
import com.pocketvcr.core.model.config.StoreTarget
import com.pocketvcr.core.model.membership.Standing
import com.pocketvcr.core.model.store.DisplayPrice
import com.pocketvcr.core.model.store.Pack
import com.pocketvcr.core.model.store.StoreItem
import com.pocketvcr.core.model.store.StorePrices
import com.pocketvcr.feature.library.ui.shelf.ShelfModel.Event
import com.pocketvcr.testing.collected
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours

internal class ShelfModelStoreTest : ShelfModelTestBase() {
  private val horror = Pack.HorrorSleeves
  private val action = Pack.ActionSleeves

  private fun flyerPromo(
    id: String,
    pack: Pack = horror,
    keepAfterTap: Boolean = false,
  ) = Promo(
    id = PromoId(id),
    target = StoreTarget.OfPack(pack).text,
    placements = listOf(Placement.ShelfFlyer.key),
    tag = PromoTag.New.key,
    keepAfterTap = keepAfterTap,
  )

  private fun buttonPromo(id: String) =
    Promo(id = PromoId(id), target = StoreTarget.OfPack(horror).text, placements = listOf(Placement.ShelfButton.key))

  private val stored: StoreDisplayState get() = checkNotNull(storeDisplay.state.value)

  private fun use(vararg promos: Promo) {
    remoteConfig.config.value = RemoteConfig(store = StoreDisplay(promos = promos.toList()))
  }

  @Test
  fun storeButton_noPromo_isShownAndNotFresh() =
    test {
      val model = model()

      assertEquals(StoreButton(promo = null, fresh = false), model.state.value.storeButton)
    }

  @Test
  fun storeButton_promoOnIt_isFresh() =
    test {
      use(buttonPromo("horror-launch"))
      val model = model()

      assertEquals(StoreButton(promo = PromoId("horror-launch"), fresh = true), model.state.value.storeButton)
    }

  @Test
  fun storeButton_promoAlreadySeen_isNotFresh() =
    test {
      use(buttonPromo("horror-launch"))
      storeDisplay.state.value = StoreDisplayState(seen = setOf(PromoId("horror-launch")))
      val model = model()

      assertEquals(
        false,
        model.state.value.storeButton
          ?.fresh,
      )
    }

  @Test
  fun storeButton_switchedOffByTheConfig_isAbsent() =
    test {
      remoteConfig.config.value =
        RemoteConfig(
          store =
            StoreDisplay(
              placements =
                mapOf(Placement.ShelfButton.key to PlacementConfig(enabled = false)),
            ),
        )
      val model = model()

      assertNull(model.state.value.storeButton)
    }

  @Test
  fun flyer_noPromo_isAbsent() =
    test {
      val model = model()

      assertNull(model.state.value.flyer)
    }

  @Test
  fun flyer_promoOnIt_isShownWithTheKnownPrice() =
    test {
      membership.knownPrices.value = StorePrices(mapOf(StoreItem.OfPack(horror) to DisplayPrice("USD 1.99")))
      use(flyerPromo("horror-flyer"))
      val model = model()

      assertEquals(
        PromoFlyer(
          promo = PromoId("horror-flyer"),
          target = StoreTarget.OfPack(horror),
          tag = PromoTag.New,
          price = DisplayPrice("USD 1.99"),
          dismissible = true,
          keepAfterTap = false,
        ),
        model.state.value.flyer,
      )
    }

  @Test
  fun flyer_noPriceYet_hasNone() =
    test {
      use(flyerPromo("horror-flyer"))
      val model = model()

      assertNull(
        model.state.value.flyer
          ?.price,
      )
    }

  @Test
  fun flyer_pricesArriveAfterTheShelf_takesThePrice() =
    test {
      use(flyerPromo("horror-flyer"))
      val model = model()

      membership.knownPrices.value = StorePrices(mapOf(StoreItem.OfPack(horror) to DisplayPrice("USD 1.99")))
      runCurrent()

      assertEquals(
        DisplayPrice("USD 1.99"),
        model.state.value.flyer
          ?.price,
      )
    }

  @Test
  fun flyer_storeAnswersWithNoPriceForIt_goes() =
    test {
      use(flyerPromo("horror-flyer"))
      val model = model()

      membership.knownPrices.value = StorePrices(mapOf(StoreItem.OfPack(action) to DisplayPrice("USD 1.99")))
      runCurrent()

      assertNull(model.state.value.flyer)
    }

  @Test
  fun openFlyer_promo_opensItsTargetAndPutsItAway() =
    test {
      use(flyerPromo("horror-flyer"))
      val model = model()
      val events = collected(model.events)

      model.openFlyer()
      runCurrent()

      assertEquals(listOf<Event>(Event.OpenStore(StoreTarget.OfPack(horror))), events)
      assertEquals(setOf(PromoId("horror-flyer")), stored.dismissed)
      assertNull(model.state.value.flyer)
    }

  @Test
  fun openFlyer_keepAfterTap_staysOnTheShelf() =
    test {
      use(flyerPromo("horror-flyer", keepAfterTap = true))
      val model = model()
      val events = collected(model.events)

      model.openFlyer()
      runCurrent()

      assertEquals(listOf<Event>(Event.OpenStore(StoreTarget.OfPack(horror))), events)
      assertTrue(
        stored.dismissed
          .isEmpty(),
      )
      assertEquals(
        PromoId("horror-flyer"),
        model.state.value.flyer
          ?.promo,
      )
    }

  @Test
  fun dismissFlyer_anotherPromoWaiting_showsItOnlyOnTheNextVisit() =
    test {
      use(flyerPromo("horror-flyer"), flyerPromo("action-flyer", pack = action))
      val model = model()

      model.dismissFlyer()
      runCurrent()

      assertEquals(setOf(PromoId("horror-flyer")), stored.dismissed)
      assertNull(model.state.value.flyer)

      model.visit()
      runCurrent()

      assertEquals(
        PromoId("action-flyer"),
        model.state.value.flyer
          ?.promo,
      )
    }

  @Test
  fun dismissFlyer_notDismissible_keepsIt() =
    test {
      use(flyerPromo("horror-flyer").copy(dismissible = false))
      val model = model()

      model.dismissFlyer()
      runCurrent()

      assertTrue(
        stored.dismissed
          .isEmpty(),
      )
      assertEquals(
        PromoId("horror-flyer"),
        model.state.value.flyer
          ?.promo,
      )
    }

  @Test
  fun storeClosed_promosOnBoth_showsNeither() =
    test {
      use(flyerPromo("horror-flyer"), buttonPromo("horror-launch"))
      val model = model(FakeMembershipRepository(storeOpen = false))

      assertNull(model.state.value.storeButton)
      assertNull(model.state.value.flyer)
      assertFalse(model.state.value.storeOpen)
    }

  @Test
  fun store_beforeTheDocumentIsRead_drawsNothingUntilItIs() =
    test {
      use(flyerPromo("horror-flyer"), buttonPromo("horror-launch"))
      val document = remoteConfig.config.value
      remoteConfig.config.value = null
      val model = model()

      assertNull(model.state.value.storeButton)
      assertNull(model.state.value.flyer)

      remoteConfig.config.value = document
      runCurrent()

      assertEquals(StoreButton(PromoId("horror-launch"), fresh = true), model.state.value.storeButton)
      assertEquals(
        PromoId("horror-flyer"),
        model.state.value.flyer
          ?.promo,
      )
    }

  @Test
  fun store_beforeWhatWasSeenAndPutAwayIsRead_drawsNothingUntilItIs() =
    test {
      use(flyerPromo("horror-flyer"), buttonPromo("horror-launch"))
      storeDisplay.state.value = null
      val model = model()

      assertNull(model.state.value.storeButton)
      assertNull(model.state.value.flyer)

      storeDisplay.state.value =
        StoreDisplayState(dismissed = setOf(PromoId("horror-flyer")), seen = setOf(PromoId("horror-launch")))
      runCurrent()

      assertEquals(StoreButton(PromoId("horror-launch"), fresh = false), model.state.value.storeButton)
      assertNull(model.state.value.flyer)
    }

  @Test
  fun flyer_guestPromoBeforeAMembersStandingIsRead_isNeverShown() =
    test {
      use(flyerPromo("horror-flyer").copy(audience = Audience.Guest.key))
      membership.standingRead.value = false
      membership.standing.value = Standing()
      val model = model()

      assertNull(model.state.value.storeButton)
      assertNull(model.state.value.flyer)

      membership.standing.value = Standing(hasCard = true)
      membership.standingRead.value = true
      runCurrent()

      assertEquals(StoreButton(), model.state.value.storeButton)
      assertNull(model.state.value.flyer)
    }

  @Test
  fun flyer_promoThatEnded_goesOnTheNextVisit() =
    test {
      use(flyerPromo("horror-flyer").copy(to = ShelfNow + 1.hours))
      val model = model()
      assertEquals(
        PromoId("horror-flyer"),
        model.state.value.flyer
          ?.promo,
      )

      clock.now = ShelfNow + 2.hours
      model.visit()
      runCurrent()

      assertNull(model.state.value.flyer)
    }

  @Test
  fun flyer_promoThatBegan_showsOnTheNextVisit() =
    test {
      use(flyerPromo("horror-flyer").copy(from = ShelfNow + 1.hours))
      val model = model()
      assertNull(model.state.value.flyer)

      clock.now = ShelfNow + 2.hours
      model.visit()
      runCurrent()

      assertEquals(
        PromoId("horror-flyer"),
        model.state.value.flyer
          ?.promo,
      )
    }

  @Test
  fun dismissFlyer_closed_countsThePutAway() =
    test {
      use(flyerPromo("horror-flyer"))
      val model = model()

      model.dismissFlyer()
      runCurrent()

      assertEquals(
        listOf(AnalyticsEvent.PromoPutAway("horror-flyer", Placement.ShelfFlyer.key)),
        analytics.all<AnalyticsEvent.PromoPutAway>(),
      )
    }

  @Test
  fun dismissFlyer_putAwayFails_saysSoAndShowsItAgain() =
    test {
      use(flyerPromo("horror-flyer"))
      val model = model(storeDisplay = unwritable)
      val events = collected(model.events)

      model.dismissFlyer()
      runCurrent()

      assertEquals(listOf<Event>(Event.Failed), events)
      assertEquals(
        PromoId("horror-flyer"),
        model.state.value.flyer
          ?.promo,
      )
      assertTrue(stored.dismissed.isEmpty())
      assertEquals(
        listOf(AnalyticsEvent.PromoPutAway("horror-flyer", Placement.ShelfFlyer.key)),
        analytics.all<AnalyticsEvent.PromoPutAway>(),
      )
    }

  @Test
  fun openFlyer_putAwayFails_opensItsTargetAndSaysNothing() =
    test {
      use(flyerPromo("horror-flyer"))
      val model = model(storeDisplay = unwritable)
      val events = collected(model.events)

      model.openFlyer()
      runCurrent()

      assertEquals(listOf<Event>(Event.OpenStore(StoreTarget.OfPack(horror))), events)
      assertNull(model.state.value.flyer)
    }

  @Test
  fun dismissFlyer_anEarlierPutAwayFailsAfterALaterOneBegan_keepsTheLaterOneHidden() =
    test {
      use(flyerPromo("horror-flyer"))
      val writes = mutableListOf<CompletableDeferred<Unit>>()
      val held =
        object : StoreDisplayRepository by storeDisplay {
          override suspend fun dismiss(promo: PromoId) {
            CompletableDeferred<Unit>().also { writes += it }.await()
            storeDisplay.dismiss(promo)
          }
        }
      val model = model(storeDisplay = held)
      val events = collected(model.events)
      model.dismissFlyer()
      runCurrent()
      model.visit()
      runCurrent()
      model.dismissFlyer()
      runCurrent()

      writes[0].completeExceptionally(IllegalStateException("The disk is full"))
      runCurrent()

      assertEquals(listOf<Event>(Event.Failed), events)
      assertNull(model.state.value.flyer)
    }

  // Throws on every put-away, as a full disk does.
  private val unwritable =
    object : StoreDisplayRepository by storeDisplay {
      override suspend fun dismiss(promo: PromoId) = throw IllegalStateException("The disk is full")
    }
}
