package com.pocketvcr.feature.membership.ui.pack

import com.pocketvcr.core.domain.look.TapeFormat
import com.pocketvcr.core.domain.membership.FakeMembershipRepository
import com.pocketvcr.core.domain.membership.Standing
import com.pocketvcr.core.domain.settings.SoundSet
import com.pocketvcr.core.domain.store.Ownership
import com.pocketvcr.core.domain.store.Pack
import com.pocketvcr.core.domain.store.StoreItem
import com.pocketvcr.core.domain.tape.FakeTapeRepository
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.platform.billing.DisplayPrice
import com.pocketvcr.core.platform.billing.PurchaseResult
import com.pocketvcr.core.platform.media.FakeExportPreviewer
import com.pocketvcr.core.platform.media.FakeLabelPictures
import com.pocketvcr.core.platform.media.OnScreenText
import com.pocketvcr.core.platform.sound.FakeSoundEffects
import com.pocketvcr.core.platform.sound.SoundCall
import com.pocketvcr.core.platform.sound.SoundSample
import com.pocketvcr.feature.membership.domain.BuyFlow
import com.pocketvcr.feature.membership.domain.Purchase
import com.pocketvcr.feature.membership.domain.PurchaseNotice
import com.pocketvcr.feature.membership.ui.MembershipModelTest
import com.pocketvcr.feature.membership.ui.Offer
import com.pocketvcr.feature.membership.ui.SaleModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

private val Price = DisplayPrice("$1.99")
private val RecRoom = StoreItem.OfPack(Pack.RecRoom)

@OptIn(ExperimentalCoroutinesApi::class)
class PackModelTest : MembershipModelTest() {
  private val repository = FakeMembershipRepository(prices = FakeMembershipRepository.pricesOf(RecRoom to Price))

  private val tapes = FakeTapeRepository()
  private val pictures = FakeLabelPictures()
  private val previewer = FakeExportPreviewer(draws = true)
  private val sounds = FakeSoundEffects()

  private fun TestScope.opened(pack: Pack = Pack.RecRoom) =
    PackModel(repository, BuyFlow(repository), tapes, pictures, previewer, sounds).also {
      it.open(pack)
      runCurrent()
    }

  @Test
  fun offer_aPackOnSale_isItsPrice() =
    test {
      assertEquals(Offer.Buy(Price), opened().state.value.offer)
    }

  @Test
  fun offer_aPackTheStoreDoesNotSell_isNotOnSale() =
    test {
      assertEquals(Offer.NotOnSale, opened(Pack.Combo).state.value.offer)
    }

  @Test
  fun offer_anIncludedPack_isOwned() =
    test {
      assertEquals(Offer.Owned, opened(Pack.Rental).state.value.offer)
    }

  @Test
  fun offer_aPackTheCustomerBought_isOwned() =
    test {
      repository.standing.value = Standing(ownership = Ownership(packs = setOf(Pack.RecRoom)))

      assertEquals(Offer.Owned, opened().state.value.offer)
    }

  @Test
  fun offer_withTheStoreOwned_isOwned() =
    test {
      repository.standing.value = Standing(ownership = Ownership(ownsTheStore = true))

      assertEquals(Offer.Owned, opened().state.value.offer)
    }

  @Test
  fun offer_anotherPackOnHold_isStillForSale() =
    test {
      repository.standing.value = Standing(holds = setOf(StoreItem.OfPack(Pack.Combo), StoreItem.Card))

      assertEquals(Offer.Buy(Price), opened().state.value.offer)
    }

  @Test
  fun buy_purchased_emitsBoughtAndOwnsThePack() =
    test {
      val model = opened()
      val events = collected(model.events)

      model.buy()
      runCurrent()

      assertEquals(listOf<SaleModel.Event>(SaleModel.Event.Bought(RecRoom)), events)
      assertEquals(listOf<StoreItem>(RecRoom), repository.bought)
      assertTrue(repository.standing.value.owns(Pack.RecRoom))
      assertEquals(Offer.Owned, model.state.value.offer)
    }

  @Test
  fun buy_pending_saysSoAndHoldsThePack() =
    test {
      repository.purchaseResult = PurchaseResult.Pending
      val model = opened()

      model.buy()
      runCurrent()

      assertEquals(Purchase.Notice(PurchaseNotice.OnHold), model.state.value.purchase)
      model.dismissNotice()
      runCurrent()
      assertEquals(Offer.OnHold, model.state.value.offer)
    }

  @Test
  fun buy_anIncludedPack_buysNothing() =
    test {
      val model = opened(Pack.Vhs)

      model.buy()
      runCurrent()

      assertTrue(repository.bought.isEmpty())
    }

  @Test
  fun sample_withTapesOnTheShelf_isTheNewestAndItsPicture() =
    test {
      tapes.add(VideoRef.Kept("older"), 1.minutes)
      val newest = tapes.add(VideoRef.Kept("newest"), 2.minutes)

      val model = opened(Pack.HorrorSleeves)

      assertEquals(
        newest.id,
        model.sample.value.tape
          ?.id,
      )
      assertEquals(listOf(newest.id), pictures.made)
    }

  @Test
  fun sample_onAnEmptyShelf_hasNoTape() =
    test {
      assertNull(opened(Pack.HorrorSleeves).sample.value.tape)
    }

  @Test
  fun sample_ofAFormatPack_isTheNewestTapeInVhsAndInTheFormat() =
    test {
      val tape = tapes.add(VideoRef.Kept("newest"), 2.minutes)

      val model = opened(Pack.Cctv)

      assertNotNull(model.sample.value.split)
      assertEquals(listOf(TapeFormat.Vhs, TapeFormat.Cctv), previewer.requests.map { it.look.format })
      assertTrue(previewer.requests.all { it.video == tape.video && it.text == OnScreenText.PlayAndCounter })
      assertTrue(previewer.requests.none { it.watermark })
    }

  @Test
  fun sample_ofAFormatPackWhoseFrameCannotBeDrawn_hasNoSplit() =
    test {
      previewer.draws = false
      tapes.add(VideoRef.Kept("newest"), 2.minutes)

      assertNull(opened(Pack.Betamax).sample.value.split)
    }

  @Test
  fun sample_ofADeckPack_drawsNothing() =
    test {
      tapes.add(VideoRef.Kept("newest"), 2.minutes)

      opened(Pack.RecRoom)

      assertTrue(previewer.requests.isEmpty())
      assertTrue(pictures.made.isEmpty())
    }

  @Test
  fun hear_onASoundPack_playsThatSetsSampleWithoutBuyingOrSwitching() =
    test {
      val model = opened(Pack.EditBaySounds)

      model.hear(SoundSample.Eject)

      assertEquals(listOf<SoundCall>(SoundCall.Auditioned(SoundSet.EditBay, SoundSample.Eject)), sounds.calls)
      assertTrue(repository.bought.isEmpty())
    }

  @Test
  fun hear_onAPackThatIsNotSounds_playsNothing() =
    test {
      opened(Pack.RecRoom).hear(SoundSample.Play)

      assertTrue(sounds.calls.isEmpty())
    }
}
