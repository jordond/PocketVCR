package com.pocketvcr.core.domain.config

import com.pocketvcr.core.data.config.FakeRemoteConfigRepository
import com.pocketvcr.core.data.config.FakeStoreDisplayRepository
import com.pocketvcr.core.data.membership.FakeMembershipRepository
import com.pocketvcr.core.model.config.Placement
import com.pocketvcr.core.model.config.Promo
import com.pocketvcr.core.model.config.PromoId
import com.pocketvcr.core.model.config.RemoteConfig
import com.pocketvcr.core.model.config.StoreDisplay
import com.pocketvcr.core.model.config.StoreTarget
import com.pocketvcr.core.model.store.Pack
import com.pocketvcr.testing.SetClock
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Instant

private val Horror = PromoId("horror")

private fun promo(placement: Placement) =
  Promo(Horror, StoreTarget.OfPack(Pack.HorrorSleeves).text, listOf(placement.key))

private fun config(vararg promos: Promo) = RemoteConfig(store = StoreDisplay(promos = promos.toList()))

class DefaultSeeStoreTest {
  private val remoteConfig = FakeRemoteConfigRepository(config(promo(Placement.ShelfButton)))
  private val storeDisplay = FakeStoreDisplayRepository()
  private val membership = FakeMembershipRepository()
  private val clock = SetClock(Instant.parse("2026-12-05T12:00:00Z"))
  private val seeStore =
    DefaultSeeStore(DefaultReadDisplay(remoteConfig, storeDisplay, membership, clock), storeDisplay)

  private val seen get() = storeDisplay.state.value?.seen

  @Test
  fun invoke_aPromoOnTheShelfButton_marksItSeen() =
    runTest {
      seeStore()

      assertEquals(setOf(Horror), seen)
    }

  @Test
  fun invoke_noPromoOnTheShelfButton_marksNothing() =
    runTest {
      remoteConfig.config.value = config(promo(Placement.ShelfFlyer))

      seeStore()

      assertEquals(emptySet(), seen)
    }

  @Test
  fun invoke_beforeTheDocumentIsRead_waitsForItAndThenMarksThePromo() =
    runTest {
      remoteConfig.config.value = null
      var done = false
      launch {
        seeStore()
        done = true
      }
      runCurrent()
      assertFalse(done, "nothing to resolve the shelf button by yet")
      assertEquals(emptySet(), seen)

      remoteConfig.config.value = config(promo(Placement.ShelfButton))
      runCurrent()

      assertTrue(done)
      assertEquals(setOf(Horror), seen)
    }
}
