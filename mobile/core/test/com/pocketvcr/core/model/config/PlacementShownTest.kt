package com.pocketvcr.core.model.config

import com.pocketvcr.core.model.membership.Standing
import com.pocketvcr.core.model.store.DisplayPrice
import com.pocketvcr.core.model.store.Ownership
import com.pocketvcr.core.model.store.Pack
import com.pocketvcr.core.model.store.PackKind
import com.pocketvcr.core.model.store.StoreItem
import com.pocketvcr.core.model.store.StorePrices
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Instant

private val Now = Instant.parse("2026-12-05T12:00:00Z")
private val Guest = Standing()
private val Member = Standing(hasCard = true)
private val Owner = Standing(ownership = Ownership(ownsTheStore = true))

private fun facts(
  storeOpen: Boolean = true,
  standing: Standing = Guest,
  stocked: Set<Pack> = Pack.entries.toSet(),
  now: Instant = Now,
  dismissed: Set<PromoId> = emptySet(),
  prices: StorePrices? = null,
) = DisplayFacts(storeOpen, standing, stocked, now, dismissed, prices)

private fun pricesFor(vararg items: StoreItem) = StorePrices(items.associateWith { DisplayPrice("USD 1.99") })

private fun promo(
  id: String,
  target: StoreTarget = StoreTarget.OfPack(Pack.HorrorSleeves),
  placement: Placement = Placement.ShelfFlyer,
  tag: PromoTag = PromoTag.New,
  audience: String = Audience.Anyone.key,
  from: Instant? = null,
  to: Instant? = null,
  keepAfterTap: Boolean = false,
) = Promo(PromoId(id), target.text, listOf(placement.key), tag.key, audience, from, to, keepAfterTap = keepAfterTap)

private fun promoted(
  id: String,
  target: StoreTarget = StoreTarget.OfPack(Pack.HorrorSleeves),
  tag: PromoTag = PromoTag.New,
) = PlacementShown.Promoted(PromoId(id), target, tag, dismissible = true)

private fun display(
  vararg promos: Promo,
  placements: Map<String, PlacementConfig> = emptyMap(),
) = StoreDisplay(placements = placements, promos = promos.toList())

class PlacementShownTest {
  @Test
  fun shown_storeClosed_isNothing() {
    val display = display(promo("horror"))

    Placement.entries.forEach { assertNull(display.shown(it, facts(storeOpen = false)), "$it") }
  }

  @Test
  fun shown_placementDisabled_isNothing() {
    val display =
      display(
        promo("horror", placement = Placement.ShelfButton),
        placements = mapOf(Placement.ShelfButton.key to PlacementConfig(enabled = false)),
      )

    assertNull(display.shown(Placement.ShelfButton, facts()))
  }

  @Test
  fun shown_aPromoThatPasses_isPromoted() {
    assertEquals(promoted("horror"), display(promo("horror")).shown(Placement.ShelfFlyer, facts()))
  }

  @Test
  fun shown_aPromoOnAnotherPlacement_isNotShownHere() {
    assertNull(display(promo("horror", placement = Placement.CopyReady)).shown(Placement.ShelfFlyer, facts()))
  }

  @Test
  fun shown_anUnparsedTarget_fallsThrough() {
    val display = display(Promo(PromoId("broken"), "pack:Nope", listOf(Placement.ShelfFlyer.key)), promo("horror"))

    assertEquals(promoted("horror"), display.shown(Placement.ShelfFlyer, facts()))
  }

  @Test
  fun shown_audienceNotTheStanding_fallsThrough() {
    val forMembers = display(promo("members", audience = Audience.Member.key))
    val forGuests = display(promo("guests", audience = Audience.Guest.key))

    assertNull(forMembers.shown(Placement.ShelfFlyer, facts(standing = Guest)))
    assertEquals(promoted("members"), forMembers.shown(Placement.ShelfFlyer, facts(standing = Member)))
    assertNull(forGuests.shown(Placement.ShelfFlyer, facts(standing = Owner)))
    assertEquals(promoted("guests"), forGuests.shown(Placement.ShelfFlyer, facts(standing = Guest)))
  }

  @Test
  fun shown_outsideItsWindow_fallsThrough() {
    val from = Instant.parse("2026-12-01T00:00:00Z")
    val to = Instant.parse("2026-12-15T00:00:00Z")
    val display = display(promo("horror", from = from, to = to))

    assertNull(display.shown(Placement.ShelfFlyer, facts(now = Instant.parse("2026-11-30T23:59:59Z"))))
    assertEquals(promoted("horror"), display.shown(Placement.ShelfFlyer, facts(now = from)))
    assertNull(display.shown(Placement.ShelfFlyer, facts(now = to)))
  }

  @Test
  fun shown_dismissed_fallsThrough() {
    assertNull(display(promo("horror")).shown(Placement.ShelfFlyer, facts(dismissed = setOf(PromoId("horror")))))
  }

  @Test
  fun shown_ownedItem_fallsThroughToTheNext() {
    val display = display(promo("horror"), promo("hi8", StoreTarget.OfPack(Pack.Hi8)))
    val ownsHorror = Standing(ownership = Ownership(packs = setOf(Pack.HorrorSleeves)))

    assertEquals(
      promoted("hi8", StoreTarget.OfPack(Pack.Hi8)),
      display.shown(Placement.ShelfFlyer, facts(standing = ownsHorror)),
    )
  }

  @Test
  fun shown_cardForAMember_fallsThrough() {
    val display = display(promo("card", StoreTarget.Card))

    assertNull(display.shown(Placement.ShelfFlyer, facts(standing = Member)))
    assertNull(display.shown(Placement.ShelfFlyer, facts(standing = Owner)))
  }

  @Test
  fun shown_ownTheStoreForAnOwner_fallsThrough() {
    val display = display(promo("own", StoreTarget.OwnTheStore))

    assertNull(display.shown(Placement.ShelfFlyer, facts(standing = Owner)))
    assertEquals(
      promoted("own", StoreTarget.OwnTheStore),
      display.shown(Placement.ShelfFlyer, facts(standing = Member)),
    )
  }

  @Test
  fun shown_packNotStocked_fallsThrough() {
    val stocked = Pack.entries.toSet() - Pack.HorrorSleeves

    assertNull(display(promo("horror")).shown(Placement.ShelfFlyer, facts(stocked = stocked)))
  }

  @Test
  fun shown_bundleWithTooFewPacksSold_fallsThrough() {
    val display = display(promo("sleeves", StoreTarget.Bundle(PackKind.Sleeves)))
    val oneSold = Pack.entries.filter { it.kind != PackKind.Sleeves || it.included || it == Pack.HorrorSleeves }.toSet()

    assertNull(display.shown(Placement.ShelfFlyer, facts(stocked = oneSold)))
    assertEquals(
      promoted("sleeves", StoreTarget.Bundle(PackKind.Sleeves)),
      display.shown(Placement.ShelfFlyer, facts()),
    )
  }

  @Test
  fun shown_bundleWhosePacksAreAllOwned_fallsThrough() {
    val sleeves = Pack.of(PackKind.Sleeves).toSet()

    assertNull(
      display(promo("sleeves", StoreTarget.Bundle(PackKind.Sleeves)))
        .shown(Placement.ShelfFlyer, facts(standing = Standing(ownership = Ownership(packs = sleeves)))),
    )
  }

  @Test
  fun shown_ownTheStoreWithTooFewPacksSold_fallsThrough() {
    val threeSold = Pack.entries.filter { it.included }.toSet() + setOf(Pack.Hi8, Pack.Cctv, Pack.Combo)

    assertNull(display(promo("own", StoreTarget.OwnTheStore)).shown(Placement.ShelfFlyer, facts(stocked = threeSold)))
  }

  @Test
  fun shown_twoThatPass_isTheFirst() {
    val display = display(promo("hi8", StoreTarget.OfPack(Pack.Hi8)), promo("horror"))

    assertEquals(promoted("hi8", StoreTarget.OfPack(Pack.Hi8)), display.shown(Placement.ShelfFlyer, facts()))
  }

  @Test
  fun shown_aPromoOnTheButton_keepsItsTagAndTarget() {
    val display = display(promo("horror", placement = Placement.ShelfButton, keepAfterTap = true))

    assertEquals(
      PlacementShown.Promoted(
        PromoId("horror"),
        StoreTarget.OfPack(Pack.HorrorSleeves),
        PromoTag.New,
        dismissible = true,
        keepAfterTap = true,
      ),
      display.shown(Placement.ShelfButton, facts()),
    )
  }

  @Test
  fun shown_shelfButtonWithNoPromo_isTheStoreForEveryone() {
    listOf(Guest, Member, Owner).forEach {
      assertEquals(
        PlacementShown.BuiltIn(StoreTarget.Store),
        StoreDisplay().shown(Placement.ShelfButton, facts(standing = it)),
      )
    }
  }

  @Test
  fun shown_shelfFlyerWithNoPromo_isNothing() {
    assertNull(StoreDisplay().shown(Placement.ShelfFlyer, facts()))
  }

  @Test
  fun shown_copyReadyWithNoPromo_isTheCardForGuestsOnly() {
    assertEquals(
      PlacementShown.BuiltIn(StoreTarget.Card),
      StoreDisplay().shown(Placement.CopyReady, facts(standing = Guest)),
    )
    assertNull(StoreDisplay().shown(Placement.CopyReady, facts(standing = Member)))
    assertNull(StoreDisplay().shown(Placement.CopyReady, facts(standing = Owner)))
  }

  @Test
  fun shown_storeTopWithNoPromo_isNothing() {
    assertNull(StoreDisplay().shown(Placement.StoreTop, facts()))
  }

  @Test
  fun shown_dismissed_fallsThroughToTheNext() {
    val display = display(promo("horror"), promo("hi8", StoreTarget.OfPack(Pack.Hi8)))

    assertEquals(
      promoted("hi8", StoreTarget.OfPack(Pack.Hi8)),
      display.shown(Placement.ShelfFlyer, facts(dismissed = setOf(PromoId("horror")))),
    )
  }

  @Test
  fun shown_theStore_isAlwaysPromoted() {
    listOf(Guest, Member, Owner).forEach {
      assertEquals(
        promoted("store", StoreTarget.Store),
        display(promo("store", StoreTarget.Store)).shown(Placement.ShelfFlyer, facts(standing = it)),
      )
    }
  }

  @Test
  fun shown_aKindWithAPackOnSaleNotOwned_isPromoted() {
    val sleeves = StoreTarget.Category(PackKind.Sleeves)
    val ownsHorror = Standing(ownership = Ownership(packs = setOf(Pack.HorrorSleeves)))

    assertEquals(
      promoted("sleeves", sleeves),
      display(promo("sleeves", sleeves)).shown(Placement.ShelfFlyer, facts(standing = ownsHorror)),
    )
  }

  @Test
  fun shown_aKindWhosePacksOnSaleAreAllOwned_fallsThrough() {
    val display = display(promo("sleeves", StoreTarget.Category(PackKind.Sleeves)))
    val sold = Pack.of(PackKind.Sleeves).filterNot { it.included }.toSet()

    assertNull(display.shown(Placement.ShelfFlyer, facts(standing = Standing(ownership = Ownership(packs = sold)))))
    assertNull(display.shown(Placement.ShelfFlyer, facts(standing = Owner)))
  }

  @Test
  fun shown_aKindWithNothingOnSale_fallsThrough() {
    val noSleeves = Pack.entries.filter { it.kind != PackKind.Sleeves || it.included }.toSet()

    assertNull(
      display(promo("sleeves", StoreTarget.Category(PackKind.Sleeves)))
        .shown(Placement.ShelfFlyer, facts(stocked = noSleeves)),
    )
  }

  @Test
  fun shown_aBundleOwned_fallsThrough() {
    val display = display(promo("sleeves", StoreTarget.Bundle(PackKind.Sleeves)))
    val bundled = Standing(ownership = Ownership(bundles = setOf(PackKind.Sleeves)))

    assertNull(display.shown(Placement.ShelfFlyer, facts(standing = bundled)))
    assertNull(display.shown(Placement.ShelfFlyer, facts(standing = Owner)))
  }

  @Test
  fun shown_anItemOnHold_fallsThroughToTheNext() {
    val display = display(promo("horror"), promo("card", StoreTarget.Card))
    val held = Standing(holds = setOf(StoreItem.OfPack(Pack.HorrorSleeves)))

    assertEquals(promoted("card", StoreTarget.Card), display.shown(Placement.ShelfFlyer, facts(standing = held)))
    assertNull(
      display(promo("card", StoreTarget.Card))
        .shown(Placement.ShelfFlyer, facts(standing = Standing(holds = setOf(StoreItem.Card)))),
    )
  }

  @Test
  fun shown_pricesNotKnownYet_keepsAPromo() {
    assertEquals(promoted("horror"), display(promo("horror")).shown(Placement.ShelfFlyer, facts(prices = null)))
  }

  @Test
  fun shown_aPromoWhoseItemTheStoreHasNoPriceFor_fallsThrough() {
    val display = display(promo("horror"), promo("action", StoreTarget.OfPack(Pack.ActionSleeves)))
    val prices = pricesFor(StoreItem.OfPack(Pack.ActionSleeves))

    assertEquals(
      promoted("action", StoreTarget.OfPack(Pack.ActionSleeves)),
      display.shown(Placement.ShelfFlyer, facts(prices = prices)),
    )
  }

  @Test
  fun shown_aPromoWhoseItemIsPriced_isPromoted() {
    val prices = pricesFor(StoreItem.OfPack(Pack.HorrorSleeves))

    assertEquals(promoted("horror"), display(promo("horror")).shown(Placement.ShelfFlyer, facts(prices = prices)))
  }

  @Test
  fun shown_theStoreTarget_needsNoPrice() {
    assertEquals(
      promoted("store", StoreTarget.Store),
      display(promo("store", StoreTarget.Store)).shown(Placement.ShelfFlyer, facts(prices = StorePrices())),
    )
  }

  @Test
  fun shown_aKindWithAPricedPackTheCustomerLacks_isPromoted() {
    val sleeves = StoreTarget.Category(PackKind.Sleeves)

    assertEquals(
      promoted("sleeves", sleeves),
      display(
        promo("sleeves", sleeves),
      ).shown(Placement.ShelfFlyer, facts(prices = pricesFor(StoreItem.OfPack(Pack.HorrorSleeves)))),
    )
  }

  @Test
  fun shown_aKindWhosePricedPacksAreAllOwned_isNothing() {
    val sleeves = StoreTarget.Category(PackKind.Sleeves)
    val owner = Standing(ownership = Ownership(packs = setOf(Pack.HorrorSleeves)))

    assertNull(
      display(promo("sleeves", sleeves))
        .shown(Placement.ShelfFlyer, facts(standing = owner, prices = pricesFor(StoreItem.OfPack(Pack.HorrorSleeves)))),
    )
  }

  @Test
  fun shown_aKindWithNoPricedPack_isNothing() {
    assertNull(
      display(promo("sleeves", StoreTarget.Category(PackKind.Sleeves)))
        .shown(Placement.ShelfFlyer, facts(prices = pricesFor(StoreItem.Card))),
    )
  }

  @Test
  fun shown_copyReadyWithTheCardUnpriced_offersNothing() {
    assertNull(display().shown(Placement.CopyReady, facts(prices = StorePrices())))
  }

  @Test
  fun shown_copyReadyWithTheCardPricedOrPricesUnknown_offersTheCard() {
    assertEquals(
      PlacementShown.BuiltIn(StoreTarget.Card),
      display().shown(Placement.CopyReady, facts(prices = pricesFor(StoreItem.Card))),
    )
    assertEquals(PlacementShown.BuiltIn(StoreTarget.Card), display().shown(Placement.CopyReady, facts(prices = null)))
  }
}
