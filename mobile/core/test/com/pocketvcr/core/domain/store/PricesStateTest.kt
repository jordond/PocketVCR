package com.pocketvcr.core.domain.store

import com.pocketvcr.core.data.membership.FakeMembershipRepository
import com.pocketvcr.core.model.store.DisplayPrice
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

private val Last = FakeMembershipRepository.cardAt(DisplayPrice("$4.99"))
private val Now = FakeMembershipRepository.cardAt(DisplayPrice("$3.99"))

class PricesStateTest {
  @Test
  fun loadPrices_neverAnswered_isLoadingThenTheAnswer() =
    runTest {
      val repository = FakeMembershipRepository(prices = Now)

      assertEquals(listOf(PricesState.Loading, PricesState.Loaded(Now)), repository.loadPrices().toList())
    }

  @Test
  fun loadPrices_answeredBefore_startsWithTheLastPrices() =
    runTest {
      val repository = FakeMembershipRepository(prices = Now, knownPrices = Last)

      assertEquals(listOf(PricesState.Loaded(Last), PricesState.Loaded(Now)), repository.loadPrices().toList())
    }

  @Test
  fun loadPrices_noAnswerEver_endsUnavailable() =
    runTest {
      val repository = FakeMembershipRepository(prices = null)

      assertEquals(listOf(PricesState.Loading, PricesState.Unavailable), repository.loadPrices().toList())
    }

  @Test
  fun loadPrices_asksTheStoreOnce() =
    runTest {
      val repository = FakeMembershipRepository(prices = Now)

      repository.loadPrices().toList()

      assertEquals(1, repository.priceRequests)
    }

  @Test
  fun shown_onlyLoadedPrices_areShown() {
    assertEquals(Now, PricesState.Loaded(Now).shown)
    assertNull(PricesState.Loading.shown)
    assertNull(PricesState.Unavailable.shown)
  }
}
