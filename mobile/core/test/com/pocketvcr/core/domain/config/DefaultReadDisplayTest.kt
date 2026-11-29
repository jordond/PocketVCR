package com.pocketvcr.core.domain.config

import com.pocketvcr.core.data.config.FakeRemoteConfigRepository
import com.pocketvcr.core.data.config.FakeStoreDisplayRepository
import com.pocketvcr.core.data.membership.FakeMembershipRepository
import com.pocketvcr.core.model.config.DisplayFacts
import com.pocketvcr.core.model.config.DisplayReading
import com.pocketvcr.core.model.config.Placement
import com.pocketvcr.core.model.config.Promo
import com.pocketvcr.core.model.config.PromoId
import com.pocketvcr.core.model.config.RemoteConfig
import com.pocketvcr.core.model.config.StoreDisplay
import com.pocketvcr.core.model.config.StoreDisplayState
import com.pocketvcr.core.model.config.StoreTarget
import com.pocketvcr.core.model.membership.Standing
import com.pocketvcr.core.model.store.DisplayPrice
import com.pocketvcr.core.model.store.Pack
import com.pocketvcr.core.model.store.StoreItem
import com.pocketvcr.core.model.store.StorePrices
import com.pocketvcr.testing.SetClock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

private val Now = Instant.parse("2026-12-05T12:00:00Z")
private val Horror = PromoId("horror")
private val Display =
  StoreDisplay(
    promos =
      listOf(
        Promo(Horror, StoreTarget.OfPack(Pack.HorrorSleeves).text, listOf(Placement.ShelfButton.key)),
      ),
  )

class DefaultReadDisplayTest {
  private val remoteConfig = FakeRemoteConfigRepository(RemoteConfig(store = Display))
  private val storeDisplay = FakeStoreDisplayRepository(StoreDisplayState(seen = setOf(Horror)))
  private val membership = FakeMembershipRepository(initial = Standing(hasCard = true))
  private val clock = SetClock(Now)
  private val readDisplay = DefaultReadDisplay(remoteConfig, storeDisplay, membership, clock)

  private fun TestScope.readings(again: Flow<Unit> = flowOf(Unit)): List<DisplayReading?> {
    val seen = mutableListOf<DisplayReading?>()
    backgroundScope.launch { readDisplay(again).collect { seen += it } }
    runCurrent()
    return seen
  }

  private fun facts(
    now: Instant = Now,
    prices: StorePrices? = null,
  ) = DisplayFacts(
    storeOpen = true,
    standing = Standing(hasCard = true),
    stocked = Pack.entries.toSet(),
    now = now,
    dismissed = emptySet(),
    prices = prices,
  )

  @Test
  fun invoke_documentNotReadYet_isNull() =
    runTest {
      remoteConfig.config.value = null

      assertEquals(listOf(null), readings())
    }

  @Test
  fun invoke_keptStateNotReadYet_isNull() =
    runTest {
      storeDisplay.state.value = null

      assertEquals(listOf(null), readings())
    }

  @Test
  fun invoke_storedStandingNotReadYet_isNull() =
    runTest {
      membership.standingRead.value = false

      assertEquals(listOf(null), readings())
    }

  @Test
  fun invoke_everythingRead_isTheDocumentsStoreWithWhatTheDeviceKnows() =
    runTest {
      assertEquals(listOf(DisplayReading(Display, facts(), seen = setOf(Horror))), readings())
    }

  @Test
  fun invoke_whatWasPutAway_isInTheFacts() =
    runTest {
      storeDisplay.state.value = StoreDisplayState(dismissed = setOf(Horror))

      assertEquals(setOf(Horror), readings().single()?.facts?.dismissed)
    }

  @Test
  fun invoke_theStoreAnswersWithPrices_isReadAgainWithThem() =
    runTest {
      val seen = readings()
      val prices = StorePrices(mapOf(StoreItem.Card to DisplayPrice("$7.99")))

      membership.knownPrices.value = prices
      runCurrent()

      assertEquals(listOf(facts(), facts(prices = prices)), seen.map { it?.facts })
    }

  @Test
  fun invoke_again_readsTheClockAgain() =
    runTest {
      val again = MutableSharedFlow<Unit>(replay = 1).apply { tryEmit(Unit) }
      val seen = readings(again)

      clock.now = Now + 1.days
      again.emit(Unit)
      runCurrent()

      assertEquals(listOf(Now, Now + 1.days), seen.map { it?.facts?.now })
    }

  @Test
  fun invoke_theClockMovesWithNothingElse_isNotReadAgain() =
    runTest {
      val seen = readings()

      clock.now = Now + 1.days
      runCurrent()

      assertEquals(listOf(Now), seen.map { it?.facts?.now })
    }
}
