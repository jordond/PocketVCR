package com.pocketvcr.feature.library.ui

import com.pocketvcr.core.domain.config.Audience
import com.pocketvcr.core.domain.config.Placement
import com.pocketvcr.core.domain.config.PlacementConfig
import com.pocketvcr.core.domain.config.Promo
import com.pocketvcr.core.domain.config.PromoId
import com.pocketvcr.core.domain.config.PromoTag
import com.pocketvcr.core.domain.config.RemoteConfig
import com.pocketvcr.core.domain.config.StoreDisplay
import com.pocketvcr.core.domain.config.StoreDisplayState
import com.pocketvcr.core.domain.config.StoreTarget
import com.pocketvcr.core.domain.membership.FakeMembershipRepository
import com.pocketvcr.core.domain.membership.Standing
import com.pocketvcr.core.domain.membership.StorePrices
import com.pocketvcr.core.domain.store.DisplayPrice
import com.pocketvcr.core.domain.store.Pack
import com.pocketvcr.core.domain.store.StoreItem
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
        Flyer(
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

      val target = model.openFlyer()
      runCurrent()

      assertEquals(StoreTarget.OfPack(horror), target)
      assertEquals(setOf(PromoId("horror-flyer")), stored.dismissed)
      assertNull(model.state.value.flyer)
    }

  @Test
  fun openFlyer_keepAfterTap_staysOnTheShelf() =
    test {
      use(flyerPromo("horror-flyer", keepAfterTap = true))
      val model = model()

      val target = model.openFlyer()
      runCurrent()

      assertEquals(StoreTarget.OfPack(horror), target)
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
      use(flyerPromo("horror-flyer").copy(to = FixedClock.Now + 1.hours))
      val model = model()
      assertEquals(
        PromoId("horror-flyer"),
        model.state.value.flyer
          ?.promo,
      )

      clock.now = FixedClock.Now + 2.hours
      model.visit()
      runCurrent()

      assertNull(model.state.value.flyer)
    }

  @Test
  fun flyer_promoThatBegan_showsOnTheNextVisit() =
    test {
      use(flyerPromo("horror-flyer").copy(from = FixedClock.Now + 1.hours))
      val model = model()
      assertNull(model.state.value.flyer)

      clock.now = FixedClock.Now + 2.hours
      model.visit()
      runCurrent()

      assertEquals(
        PromoId("horror-flyer"),
        model.state.value.flyer
          ?.promo,
      )
    }
}
