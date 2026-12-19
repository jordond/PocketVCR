package com.pocketvcr.feature.membership.ui.pack

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.data.analytics.NoAnalytics
import com.pocketvcr.core.data.membership.FakeMembershipRepository
import com.pocketvcr.core.data.tape.FakeTapeRepository
import com.pocketvcr.core.data.tape.addVideo
import com.pocketvcr.core.domain.config.FakeSeeStore
import com.pocketvcr.core.domain.export.FakeExportInputs
import com.pocketvcr.core.domain.review.FakeReviewPrompter
import com.pocketvcr.core.domain.store.DefaultFormatComparison
import com.pocketvcr.core.domain.tape.play.DefaultSettleFrame
import com.pocketvcr.core.domain.tape.play.DefaultTapeAvailability
import com.pocketvcr.core.domain.tape.sleeve.FakeTapeLabels
import com.pocketvcr.core.model.export.ExportFrom
import com.pocketvcr.core.model.export.OnScreenText
import com.pocketvcr.core.model.look.PictureRatio
import com.pocketvcr.core.model.look.TapeFormat
import com.pocketvcr.core.model.membership.Standing
import com.pocketvcr.core.model.settings.SoundSet
import com.pocketvcr.core.model.store.BillingPurchaseOutcome
import com.pocketvcr.core.model.store.DisplayPrice
import com.pocketvcr.core.model.store.Ownership
import com.pocketvcr.core.model.store.Pack
import com.pocketvcr.core.model.store.StoreItem
import com.pocketvcr.core.model.tape.NewPart
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.media.FakeExportPreviewer
import com.pocketvcr.core.platform.media.FakeVideoProber
import com.pocketvcr.core.platform.media.copies.FakeTapeCopies
import com.pocketvcr.core.platform.sound.FakeSoundEffects
import com.pocketvcr.core.platform.sound.SoundCall
import com.pocketvcr.core.platform.sound.SoundDemo
import com.pocketvcr.core.platform.video.FakeVideoAccess
import com.pocketvcr.core.platform.video.FakeVideoDownloads
import com.pocketvcr.feature.membership.domain.PurchaseController
import com.pocketvcr.feature.membership.domain.PurchaseNotice
import com.pocketvcr.feature.membership.domain.PurchaseState
import com.pocketvcr.feature.membership.ui.ItemOffer
import com.pocketvcr.feature.membership.ui.SaleController
import com.pocketvcr.testing.ModelTest
import com.pocketvcr.testing.collected
import com.pocketvcr.testing.playable
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

private val Price = DisplayPrice("$1.99")
private val RecRoom = StoreItem.OfPack(Pack.RecRoom)

class PackModelTest : ModelTest() {
  private val repository = FakeMembershipRepository(prices = FakeMembershipRepository.pricesOf(RecRoom to Price))

  private val tapes = FakeTapeRepository()
  private val pictures = FakeTapeLabels()
  private val previewer = FakeExportPreviewer(draws = true)
  private val sounds = FakeSoundEffects()
  private val prober = FakeVideoProber()
  private val settleFrame = DefaultSettleFrame(tapes, prober, FakeVideoDownloads())

  private val seeStore = FakeSeeStore()

  @Test
  fun opened_seesTheStore() =
    test {
      opened()

      assertEquals(1, seeStore.opened)
    }

  private fun TestScope.opened(pack: Pack = Pack.RecRoom) =
    PackModel(
      pack,
      repository,
      SaleController(repository, PurchaseController(repository, NoAnalytics, FakeReviewPrompter())),
      tapes,
      pictures,
      DefaultFormatComparison(
        previewer,
        FakeExportInputs(),
        DefaultTapeAvailability(FakeVideoAccess(), FakeTapeCopies()),
      ),
      sounds,
      settleFrame,
      seeStore,
    ).also {
      runCurrent()
    }

  @Test
  fun offer_aPackOnSale_isItsPrice() =
    test {
      assertEquals(ItemOffer.Buy(Price), opened().state.value.offer)
    }

  @Test
  fun offer_aPackTheStoreDoesNotSell_isNotOnSale() =
    test {
      assertEquals(ItemOffer.NotOnSale, opened(Pack.Combo).state.value.offer)
    }

  @Test
  fun offer_anIncludedPack_isOwned() =
    test {
      assertEquals(ItemOffer.Owned, opened(Pack.Rental).state.value.offer)
    }

  @Test
  fun offer_aPackTheCustomerBought_isOwned() =
    test {
      repository.standing.value = Standing(ownership = Ownership(packs = setOf(Pack.RecRoom)))

      assertEquals(ItemOffer.Owned, opened().state.value.offer)
    }

  @Test
  fun offer_withTheStoreOwned_isOwned() =
    test {
      repository.standing.value = Standing(ownership = Ownership(ownsTheStore = true))

      assertEquals(ItemOffer.Owned, opened().state.value.offer)
    }

  @Test
  fun offer_anotherPackOnHold_isStillForSale() =
    test {
      repository.standing.value = Standing(holds = setOf(StoreItem.OfPack(Pack.Combo), StoreItem.Card))

      assertEquals(ItemOffer.Buy(Price), opened().state.value.offer)
    }

  @Test
  fun buy_purchased_emitsBoughtAndOwnsThePack() =
    test {
      val model = opened()
      val events = collected(model.events)

      model.buy()
      runCurrent()

      assertEquals(listOf<PackModel.Event>(PackModel.Event.Bought(RecRoom)), events)
      assertEquals(listOf<StoreItem>(RecRoom), repository.bought)
      assertTrue(repository.standing.value.owns(Pack.RecRoom))
      assertEquals(ItemOffer.Owned, model.state.value.offer)
    }

  @Test
  fun buy_pending_saysSoAndHoldsThePack() =
    test {
      repository.purchaseOutcome = BillingPurchaseOutcome.Pending
      val model = opened()

      model.buy()
      runCurrent()

      assertEquals(PurchaseState.Notice(PurchaseNotice.OnHold), model.state.value.sale.purchase)
      model.dismissNotice()
      runCurrent()
      assertEquals(ItemOffer.OnHold, model.state.value.offer)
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
      tapes.addVideo(VideoRef.Kept("older"), 1.minutes)
      val newest = tapes.addVideo(VideoRef.Kept("newest"), 2.minutes)

      val model = opened(Pack.HorrorSleeves)

      assertEquals(
        newest.id,
        model.state.value.sample.tape
          ?.id,
      )
      assertEquals(listOf(newest.id), pictures.made)
    }

  @Test
  fun sample_onAnEmptyShelf_hasNoTape() =
    test {
      assertNull(
        opened(Pack.HorrorSleeves)
          .state.value.sample.tape,
      )
    }

  @Test
  fun sample_ofAFormatPack_isTheNewestTapeInVhsAndInTheFormat() =
    test {
      val tape = tapes.addVideo(VideoRef.Kept("newest"), 2.minutes)

      val model = opened(Pack.Cctv)

      assertNotNull(model.state.value.sample.split)
      assertEquals(listOf(TapeFormat.Vhs, TapeFormat.Cctv), previewer.requests.map { it.look.format })
      assertTrue(
        previewer.requests.all { it.video == tape.parts.first().video && it.text == OnScreenText.PlayAndCounter },
      )
      assertTrue(previewer.requests.none { it.watermark })
    }

  @Test
  fun sample_ofATapeOfOneWholeVideo_isDrawnFromItsOriginalAsACopyOfItIs() =
    test {
      tapes.addVideo(VideoRef.Kept("newest"), 2.minutes)

      opened(Pack.Cctv)

      assertEquals(setOf(ExportFrom.Originals), previewer.requests.map { it.from }.toSet())
    }

  @Test
  fun sample_ofATrimmedTape_isDrawnInTheTapesFrameFromTheCopies() =
    test {
      val tape = tapes.addVideo(VideoRef.Kept("newest"), 2.minutes)
      tapes.setTrim(tape.id, tape.parts.single().id, from = 10.seconds, to = 50.seconds)

      opened(Pack.Cctv)

      assertEquals(setOf(ExportFrom.Copies), previewer.requests.map { it.from }.toSet())
      assertEquals(4.seconds, previewer.requests.first().at)
    }

  @Test
  fun sample_ofATapeOfSeveral_isDrawnFromTheFirstVideoInTheTapesFrameFromTheCopies() =
    test {
      val tape = tapes.addVideo(VideoRef.Kept("newest"), 2.minutes)
      tapes.addParts(tape.id, listOf(NewPart(VideoRef.Kept("second"), 1.minutes, recordedAt = null)))

      opened(Pack.Cctv)

      assertEquals(setOf(ExportFrom.Copies), previewer.requests.map { it.from }.toSet())
      assertEquals(tape.frame, previewer.requests.first().frame)
      assertEquals(VideoRef.Kept("newest"), previewer.requests.first().video)
    }

  @Test
  fun sample_ofATapeWhoseFrameIsProvisional_isDrawnInTheShapeOfItsFirstVideo() =
    test {
      val video = VideoRef.Kept("tall")
      prober.outcomes[video] = playable(1.minutes, IntSize(1080, 1920))
      tapes.add(NewPart(video, 1.minutes, recordedAt = null))

      opened(Pack.Cctv)

      assertEquals(setOf(PictureRatio(1080, 1920)), previewer.requests.map { it.frame }.toSet())
    }

  @Test
  fun sample_ofAFormatPackWhoseFrameCannotBeDrawn_hasNoSplit() =
    test {
      previewer.draws = false
      tapes.addVideo(VideoRef.Kept("newest"), 2.minutes)

      assertNull(
        opened(Pack.Betamax)
          .state.value.sample.split,
      )
    }

  @Test
  fun sample_ofADeckPack_drawsNothing() =
    test {
      tapes.addVideo(VideoRef.Kept("newest"), 2.minutes)

      opened(Pack.RecRoom)

      assertTrue(previewer.requests.isEmpty())
      assertTrue(pictures.made.isEmpty())
    }

  @Test
  fun hear_onASoundPack_playsThatSetsSampleWithoutBuyingOrSwitching() =
    test {
      val model = opened(Pack.EditBaySounds)

      model.hear(SoundDemo.Eject)

      assertEquals(listOf<SoundCall>(SoundCall.Auditioned(SoundSet.EditBay, SoundDemo.Eject)), sounds.calls)
      assertTrue(repository.bought.isEmpty())
    }

  @Test
  fun hear_onAPackThatIsNotSounds_playsNothing() =
    test {
      opened(Pack.RecRoom).hear(SoundDemo.Play)

      assertTrue(sounds.calls.isEmpty())
    }
}
