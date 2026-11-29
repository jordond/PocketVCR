package com.pocketvcr.core.data.membership

import com.pocketvcr.core.model.membership.RestoreOutcome
import com.pocketvcr.core.model.membership.Standing
import com.pocketvcr.core.model.store.AppUserId
import com.pocketvcr.core.model.store.BillingFailure
import com.pocketvcr.core.model.store.BillingPurchaseOutcome
import com.pocketvcr.core.model.store.DisplayPrice
import com.pocketvcr.core.model.store.EntitlementId
import com.pocketvcr.core.model.store.Ownership
import com.pocketvcr.core.model.store.Pack
import com.pocketvcr.core.model.store.ProductId
import com.pocketvcr.core.model.store.StoreItem
import com.pocketvcr.core.model.store.StorePrices
import com.pocketvcr.core.model.store.item
import com.pocketvcr.core.model.store.owns
import com.pocketvcr.core.platform.billing.BillingRestoreOutcome
import com.pocketvcr.core.platform.billing.Entitlements
import com.pocketvcr.core.platform.billing.FakeBilling
import com.pocketvcr.core.platform.billing.PricedProduct
import com.pocketvcr.core.platform.storage.MemoryPersistedFactory
import com.pocketvcr.testing.SetClock
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

private val Zone = TimeZone.UTC
private val Today = LocalDate(2026, 11, 14)
private val BoughtOn = LocalDate(2026, 3, 2)
private val Member = Entitlements(mapOf(MembershipEntitlement to null))
private val MemberSinceMarch = Entitlements(mapOf(MembershipEntitlement to BoughtOn.atStartOfDayIn(Zone)))

private val Horror = checkNotNull(Pack.HorrorSleeves.item)
private val RecRoom = checkNotNull(Pack.RecRoom.item)

private fun holding(vararg items: StoreItem) = Entitlements(items.associate { it.entitlement to null })

private val Midnight = Today.atStartOfDayIn(Zone)

class DefaultMembershipRepositoryTest {
  private val billing = FakeBilling()
  private val persisted = MemoryPersistedFactory()
  private val override = FakeStandingOverride()

  private fun TestScope.repository(started: Boolean = true) =
    DefaultMembershipRepository(billing, persisted, backgroundScope, SetClock(Midnight), { Zone }, override)
      .also { if (started) it.start() }

  private fun TestScope.arrivalsOf(repository: DefaultMembershipRepository): List<StoreItem> {
    val arrivals = mutableListOf<StoreItem>()
    backgroundScope.launch { repository.arrivals.collect { arrivals += it } }
    return arrivals
  }

  @Test
  fun knownPrices_notStarted_areNotAsked() =
    runTest(UnconfinedTestDispatcher()) {
      assertNull(repository(started = false).knownPrices.value)
    }

  @Test
  fun knownPrices_started_areAskedAtOnce() =
    runTest(UnconfinedTestDispatcher()) {
      assertEquals(StorePrices(), repository().knownPrices.value, "asked, and the store has nothing on sale")
    }

  @Test
  fun standing_withNothingStored_isAGuests() =
    runTest(UnconfinedTestDispatcher()) {
      assertEquals(Standing(), repository().standing.value)
    }

  @Test
  fun appUserId_billingNamesTheCustomer_isTheirs() =
    runTest(UnconfinedTestDispatcher()) {
      val named = AppUserId("\$RCAnonymousID:abc")
      val repository =
        DefaultMembershipRepository(
          FakeBilling(appUserId = named),
          persisted,
          backgroundScope,
          SetClock(Midnight),
          { Zone },
          override,
        )

      assertEquals(named, repository.appUserId)
    }

  @Test
  fun join_purchased_makesAMemberSinceToday() =
    runTest(UnconfinedTestDispatcher()) {
      val repository = repository()

      assertEquals(BillingPurchaseOutcome.Purchased, repository.buy(StoreItem.Card))

      assertEquals(Standing(hasCard = true, memberSince = Today), repository.standing.value)
      assertEquals(listOf(StoreItem.Card.product), billing.purchased)
    }

  @Test
  fun join_purchasedAndTheStoreGivesADate_isAMemberSinceThatDate() =
    runTest(UnconfinedTestDispatcher()) {
      val repository = repository()
      billing.entitlements.value = MemberSinceMarch

      repository.buy(StoreItem.Card)

      assertEquals(BoughtOn, repository.standing.value.memberSince)
    }

  @Test
  fun join_cancelled_leavesAGuest() =
    runTest(UnconfinedTestDispatcher()) {
      billing.purchaseOutcome = BillingPurchaseOutcome.Cancelled
      val repository = repository()

      repository.buy(StoreItem.Card)

      assertEquals(Standing(), repository.standing.value)
    }

  @Test
  fun join_pending_isAGuestOnHold() =
    runTest(UnconfinedTestDispatcher()) {
      billing.purchaseOutcome = BillingPurchaseOutcome.Pending
      val repository = repository()

      repository.buy(StoreItem.Card)

      assertEquals(Standing(holds = setOf(StoreItem.Card)), repository.standing.value)
    }

  @Test
  fun standing_onHoldInASecondRepository_isStillOnHold() =
    runTest(UnconfinedTestDispatcher()) {
      billing.purchaseOutcome = BillingPurchaseOutcome.Pending
      repository().buy(StoreItem.Card)

      assertTrue(repository().standing.value.pending)
    }

  @Test
  fun standing_storeAnswersWithoutTheEntitlementWhileOnHold_staysOnHold() =
    runTest(UnconfinedTestDispatcher()) {
      billing.purchaseOutcome = BillingPurchaseOutcome.Pending
      val repository = repository()
      repository.buy(StoreItem.Card)

      billing.entitlements.value = Entitlements.None

      assertTrue(repository.standing.value.pending)
    }

  @Test
  fun arrivals_theEntitlementArrivesWhileOnHold_emitsAndEndsTheHold() =
    runTest(UnconfinedTestDispatcher()) {
      billing.purchaseOutcome = BillingPurchaseOutcome.Pending
      val repository = repository()
      val arrivals = arrivalsOf(repository)
      repository.buy(StoreItem.Card)

      billing.entitlements.value = Member

      assertEquals(listOf<StoreItem>(StoreItem.Card), arrivals)
      assertEquals(Standing(hasCard = true, memberSince = Today), repository.standing.value)
    }

  @Test
  fun arrivals_theEntitlementArrivesWithNoHold_emitsNothing() =
    runTest(UnconfinedTestDispatcher()) {
      val repository = repository()
      val arrivals = arrivalsOf(repository)

      billing.entitlements.value = Member

      assertEquals(emptyList(), arrivals)
    }

  @Test
  fun arrivals_aLaterPurchaseResolvesTheHold_emitsNothing() =
    runTest(UnconfinedTestDispatcher()) {
      billing.purchaseOutcome = BillingPurchaseOutcome.Pending
      val repository = repository()
      val arrivals = arrivalsOf(repository)
      repository.buy(StoreItem.Card)
      billing.purchaseOutcome = BillingPurchaseOutcome.Purchased
      billing.onPurchase = { billing.entitlements.value = Member }

      repository.buy(StoreItem.Card)

      assertEquals(emptyList(), arrivals)
      assertEquals(Standing(hasCard = true, memberSince = Today), repository.standing.value)
    }

  @Test
  fun standing_storeSilentAfterJoining_staysAMemberInASecondRepository() =
    runTest(UnconfinedTestDispatcher()) {
      repository().buy(StoreItem.Card)

      assertTrue(repository().standing.value.isMember)
    }

  @Test
  fun standing_storeAnswersWithTheEntitlement_becomesAMember() =
    runTest(UnconfinedTestDispatcher()) {
      val repository = repository()

      billing.entitlements.value = MemberSinceMarch

      assertEquals(Standing(hasCard = true, memberSince = BoughtOn), repository.standing.value)
    }

  @Test
  fun standing_storeAnswersWithoutTheEntitlement_stopsBeingAMemberAndKeepsTheDate() =
    runTest(UnconfinedTestDispatcher()) {
      val repository = repository()
      repository.buy(StoreItem.Card)

      billing.entitlements.value = Entitlements.None

      assertEquals(Standing(memberSince = Today), repository.standing.value)
    }

  @Test
  fun standing_withAnOverride_isTheOverride() =
    runTest(UnconfinedTestDispatcher()) {
      val repository = repository()

      override.set(Standing(hasCard = true))

      assertTrue(repository.standing.value.isMember)
    }

  @Test
  fun standing_overrideCleared_isTheStoredOne() =
    runTest(UnconfinedTestDispatcher()) {
      val repository = repository()
      override.set(Standing(hasCard = true))

      override.set(null)

      assertEquals(Standing(), repository.standing.value)
    }

  @Test
  fun restore_withTheEntitlement_isRestoredAndAMember() =
    runTest(UnconfinedTestDispatcher()) {
      billing.restoreOutcome = BillingRestoreOutcome.Restored(MemberSinceMarch)
      val repository = repository()

      assertEquals(RestoreOutcome.Restored(setOf(StoreItem.Card)), repository.restore())
      assertEquals(Standing(hasCard = true, memberSince = BoughtOn), repository.standing.value)
    }

  @Test
  fun restore_withTheEntitlementWhileOnHold_emitsNoArrival() =
    runTest(UnconfinedTestDispatcher()) {
      billing.purchaseOutcome = BillingPurchaseOutcome.Pending
      val repository = repository()
      val arrivals = arrivalsOf(repository)
      repository.buy(StoreItem.Card)
      billing.restoreOutcome = BillingRestoreOutcome.Restored(Member)
      billing.onRestore = { billing.entitlements.value = Member }

      repository.restore()

      assertEquals(emptyList(), arrivals)
      assertFalse(repository.standing.value.pending)
    }

  @Test
  fun restore_withoutTheEntitlement_isNothingToRestore() =
    runTest(UnconfinedTestDispatcher()) {
      assertEquals(RestoreOutcome.NothingToRestore, repository().restore())
    }

  @Test
  fun restore_withoutTheEntitlementWhileOnHold_endsTheHold() =
    runTest(UnconfinedTestDispatcher()) {
      billing.purchaseOutcome = BillingPurchaseOutcome.Pending
      val repository = repository()
      repository.buy(StoreItem.Card)

      repository.restore()

      assertEquals(Standing(), repository.standing.value)
    }

  @Test
  fun restore_failed_keepsAMember() =
    runTest(UnconfinedTestDispatcher()) {
      val repository = repository()
      repository.buy(StoreItem.Card)
      billing.restoreOutcome = BillingRestoreOutcome.Failed(BillingFailure.Network)

      assertEquals(RestoreOutcome.Failed(BillingFailure.Network), repository.restore())
      assertTrue(repository.standing.value.isMember)
    }

  @Test
  fun prices_theCardOnSale_isItsPrice() =
    runTest(UnconfinedTestDispatcher()) {
      billing.onSale = listOf(PricedProduct(StoreItem.Card.product, DisplayPrice("$7.99")))

      assertEquals(StorePrices(mapOf(StoreItem.Card to DisplayPrice("$7.99"))), repository().prices())
    }

  @Test
  fun prices_theCardNotOnSale_hasNoPrice() =
    runTest(UnconfinedTestDispatcher()) {
      billing.onSale = listOf(PricedProduct(ProductId("something_else"), DisplayPrice("$0.99")))

      assertEquals(StorePrices(), repository().prices())
    }

  @Test
  fun prices_theStoreDoesNotAnswer_isNull() =
    runTest(UnconfinedTestDispatcher()) {
      billing.onSale = null

      assertNull(repository().prices())
    }

  @Test
  fun prices_packsOnSale_areTheirPrices() =
    runTest(UnconfinedTestDispatcher()) {
      billing.onSale =
        listOf(
          PricedProduct(Horror.product, DisplayPrice("$0.99")),
          PricedProduct(StoreItem.OwnTheStore.product, DisplayPrice("$14.99")),
        )

      val prices = repository().prices()

      assertEquals(DisplayPrice("$0.99"), prices?.get(Horror))
      assertEquals(DisplayPrice("$14.99"), prices?.get(StoreItem.OwnTheStore))
      assertNull(prices?.get(RecRoom))
    }

  @Test
  fun entitlement_ofAPack_isNamedAsItsProduct() {
    assertEquals(EntitlementId("sleeves_horror"), Horror.entitlement)
    assertEquals(EntitlementId("own_the_store"), StoreItem.OwnTheStore.entitlement)
  }

  @Test
  fun buy_everyItemPurchased_isHeld() =
    runTest(UnconfinedTestDispatcher()) {
      val repository = repository()

      StoreItem.all.forEach { repository.buy(it) }

      assertEquals(StoreItem.all.map { it.product }, billing.purchased)
      assertTrue(StoreItem.all.all(repository.standing.value::has))
    }

  @Test
  fun buy_aPackPurchased_ownsItAndStaysAGuest() =
    runTest(UnconfinedTestDispatcher()) {
      val repository = repository()

      repository.buy(Horror)

      assertEquals(Standing(ownership = Ownership(packs = setOf(Pack.HorrorSleeves))), repository.standing.value)
    }

  @Test
  fun buy_aSecondPackWhileTheStoreIsSilent_keepsTheFirst() =
    runTest(UnconfinedTestDispatcher()) {
      val repository = repository()
      repository.buy(Horror)

      repository.buy(RecRoom)

      assertEquals(setOf(Pack.HorrorSleeves, Pack.RecRoom), repository.standing.value.ownership.packs)
    }

  @Test
  fun buy_aPackPending_holdsOnlyThatPack() =
    runTest(UnconfinedTestDispatcher()) {
      billing.purchaseOutcome = BillingPurchaseOutcome.Pending
      val repository = repository()

      repository.buy(Horror)

      assertEquals(Standing(holds = setOf(Horror)), repository.standing.value)
      assertFalse(repository.standing.value.pending)
    }

  @Test
  fun arrivals_aPackArrivesWhileOnHold_emitsItAndKeepsTheOtherHold() =
    runTest(UnconfinedTestDispatcher()) {
      billing.purchaseOutcome = BillingPurchaseOutcome.Pending
      val repository = repository()
      val arrivals = arrivalsOf(repository)
      repository.buy(Horror)
      repository.buy(RecRoom)

      billing.entitlements.value = holding(Horror)

      assertEquals(listOf(Horror), arrivals)
      assertEquals(setOf(RecRoom), repository.standing.value.holds)
      assertTrue(repository.standing.value.owns(Pack.HorrorSleeves))
    }

  @Test
  fun standing_theStoreNoLongerHasAPack_stopsOwningIt() =
    runTest(UnconfinedTestDispatcher()) {
      val repository = repository()
      repository.buy(Horror)
      repository.buy(RecRoom)

      billing.entitlements.value = holding(RecRoom)

      assertEquals(setOf(Pack.RecRoom), repository.standing.value.ownership.packs)
    }

  @Test
  fun buy_ownTheStore_isAMemberWhoOwnsEveryPack() =
    runTest(UnconfinedTestDispatcher()) {
      val repository = repository()

      repository.buy(StoreItem.OwnTheStore)

      val standing = repository.standing.value
      assertTrue(standing.isMember)
      assertFalse(standing.hasCard)
      assertEquals(Today, standing.memberSince)
      assertTrue(Pack.entries.all(standing::owns))
      assertTrue(standing.has(StoreItem.Card))
    }

  @Test
  fun standing_ownTheStoreRefunded_keepsThePacksBoughtAlone() =
    runTest(UnconfinedTestDispatcher()) {
      val repository = repository()
      billing.entitlements.value = holding(StoreItem.OwnTheStore, Horror)

      billing.entitlements.value = holding(Horror)

      val standing = repository.standing.value
      assertFalse(standing.isMember)
      assertEquals(Today, standing.memberSince)
      assertTrue(standing.owns(Pack.HorrorSleeves))
      assertFalse(standing.owns(Pack.RecRoom))
    }

  @Test
  fun restore_withPacks_saysWhatCameBack() =
    runTest(UnconfinedTestDispatcher()) {
      billing.restoreOutcome = BillingRestoreOutcome.Restored(holding(Horror, StoreItem.OwnTheStore))
      val repository = repository()

      assertEquals(RestoreOutcome.Restored(setOf(Horror, StoreItem.OwnTheStore)), repository.restore())
      assertTrue(repository.standing.value.ownership.ownsTheStore)
    }

  @Test
  fun restore_withoutAPackOnHold_endsItsHold() =
    runTest(UnconfinedTestDispatcher()) {
      billing.purchaseOutcome = BillingPurchaseOutcome.Pending
      val repository = repository()
      repository.buy(Horror)

      repository.restore()

      assertEquals(Standing(), repository.standing.value)
    }

  @Test
  fun standing_storedBeforePacks_stillLoads() =
    runTest(UnconfinedTestDispatcher()) {
      val before = """{"isMember":true,"memberSince":"2026-03-02","pending":false}"""

      val standing = Lenient.decodeFromString(Standing.serializer(), before)

      assertEquals(Standing(hasCard = true, memberSince = BoughtOn), standing)
    }

  @Test
  fun standing_withHoldsAndPacks_survivesStorage() {
    val standing =
      Standing(
        hasCard = true,
        ownership = Ownership(packs = setOf(Pack.Betamax), ownsTheStore = true),
        holds = setOf(StoreItem.Card, StoreItem.OwnTheStore, Horror),
      )

    val json = Json.encodeToString(Standing.serializer(), standing)

    assertEquals(standing, Json.decodeFromString(Standing.serializer(), json))
  }
}

private val Lenient = Json { ignoreUnknownKeys = true }
