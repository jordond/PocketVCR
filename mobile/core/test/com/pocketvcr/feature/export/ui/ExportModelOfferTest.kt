package com.pocketvcr.feature.export.ui

import com.pocketvcr.core.data.analytics.FakeAnalytics
import com.pocketvcr.core.data.config.FakeRemoteConfigRepository
import com.pocketvcr.core.data.config.FakeStoreDisplayRepository
import com.pocketvcr.core.data.membership.FakeMembershipRepository
import com.pocketvcr.core.data.settings.FakeSettingsRepository
import com.pocketvcr.core.data.tape.FakeTapeRepository
import com.pocketvcr.core.data.tape.addVideo
import com.pocketvcr.core.domain.config.DefaultReadDisplay
import com.pocketvcr.core.domain.export.DefaultPlanExport
import com.pocketvcr.core.domain.export.DefaultPreviewExport
import com.pocketvcr.core.domain.export.FakeExportInputs
import com.pocketvcr.core.domain.export.FakeExportSession
import com.pocketvcr.core.domain.membership.GateRequests
import com.pocketvcr.core.domain.review.FakeReviewPrompter
import com.pocketvcr.core.domain.tape.play.DefaultSettleFrame
import com.pocketvcr.core.domain.tape.play.DefaultTapeAvailability
import com.pocketvcr.core.model.analytics.AnalyticsEvent
import com.pocketvcr.core.model.analytics.StoreDoor
import com.pocketvcr.core.model.config.Placement
import com.pocketvcr.core.model.config.Promo
import com.pocketvcr.core.model.config.PromoId
import com.pocketvcr.core.model.config.RemoteConfig
import com.pocketvcr.core.model.config.StoreDisplay
import com.pocketvcr.core.model.config.StoreDisplayState
import com.pocketvcr.core.model.config.StoreTarget
import com.pocketvcr.core.model.export.ExportState
import com.pocketvcr.core.model.membership.Standing
import com.pocketvcr.core.model.store.DisplayPrice
import com.pocketvcr.core.model.store.StoreItem
import com.pocketvcr.core.model.store.StorePrices
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.media.FakeExportPreviewer
import com.pocketvcr.core.platform.media.FakeTapeExporter
import com.pocketvcr.core.platform.media.FakeTapePlayer
import com.pocketvcr.core.platform.media.FakeVideoProber
import com.pocketvcr.core.platform.media.FakeVideoThumbnailer
import com.pocketvcr.core.platform.media.TapePlayerFactory
import com.pocketvcr.core.platform.media.copies.FakeTapeCopies
import com.pocketvcr.core.platform.storage.FreeSpace
import com.pocketvcr.core.platform.video.FakeVideoAccess
import com.pocketvcr.core.platform.video.FakeVideoDownloads
import com.pocketvcr.feature.export.ui.ExportModel.Event
import com.pocketvcr.feature.export.ui.ExportStep
import com.pocketvcr.testing.ModelTest
import com.pocketvcr.testing.SetClock
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

private val Member = Standing(hasCard = true)
private val CardPrice = DisplayPrice("USD 4.99")

private val Now = Instant.parse("2026-12-01T12:00:00Z")

private val OwnAfterCopy =
  RemoteConfig(
    store =
      StoreDisplay(
        promos =
          listOf(
            Promo(
              id = PromoId("own-after-copy"),
              target = StoreTarget.OwnTheStore.text,
              placements = listOf(Placement.CopyReady.key),
              audience = "member",
            ),
          ),
      ),
  )

class ExportModelOfferTest : ModelTest() {
  private val gates = GateRequests()
  private val repository = FakeTapeRepository()
  private val exporter = FakeTapeExporter().also { it.frameHeight = 1080 }
  private val inputs = FakeExportInputs()
  private val session = FakeExportSession()
  private var config = FakeRemoteConfigRepository()
  private var display = FakeStoreDisplayRepository()
  private var membership = FakeMembershipRepository()
  private val clock = SetClock(Now)
  private val analytics = FakeAnalytics()

  private suspend fun TestScope.done(meanwhile: () -> Unit = {}): ExportModel {
    val settings = FakeSettingsRepository()
    val settleFrame = DefaultSettleFrame(repository, FakeVideoProber(), FakeVideoDownloads())
    val tape = repository.addVideo(VideoRef.File("holiday.mp4"), 3.minutes)
    val model =
      ExportModel(
        tape.id,
        repository,
        settings,
        session,
        membership,
        DefaultPlanExport(
          settleFrame,
          DefaultTapeAvailability(
            FakeVideoAccess(),
            FakeTapeCopies(),
          ),
          settings,
          inputs,
          exporter,
          FreeSpace {
            null
          },
          membership,
          FakeTapeCopies(),
          FakeVideoProber(),
        ),
        DefaultPreviewExport(
          inputs,
          FakeExportPreviewer(),
          FakeVideoThumbnailer(),
          DefaultTapeAvailability(FakeVideoAccess(), FakeTapeCopies()),
        ),
        TapePlayerFactory { FakeTapePlayer() },
        DefaultReadDisplay(config, display, membership, clock),
        FakeReviewPrompter(),
        analytics,
        gates,
        appScope,
      )
    runCurrent()
    meanwhile()
    session.current.value = ExportState.Finished(tape.id, VideoRef.File("out.mp4"), "holiday")
    runCurrent()
    return model
  }

  private val ExportModel.offer: CopyOffer?
    get() = assertIs<ExportStep.Done>(state.value.step).offer

  @Test
  fun guest_isOfferedTheCardAtItsPrice() =
    test {
      membership = FakeMembershipRepository(knownPrices = StorePrices(mapOf(StoreItem.Card to CardPrice)))

      val offer = done().offer

      assertEquals(CopyOffer(StoreTarget.Card, CardPrice, member = false), offer)
    }

  @Test
  fun guest_withNoPriceYet_isOfferedTheCardWithoutOne() =
    test {
      assertEquals(CopyOffer(StoreTarget.Card, price = null, member = false), done().offer)
    }

  @Test
  fun guest_pricesArriveAfterTheCopy_takesThePrice() =
    test {
      val model = done()

      membership.knownPrices.value = StorePrices(mapOf(StoreItem.Card to CardPrice))
      runCurrent()

      assertEquals(CardPrice, model.offer?.price)
    }

  @Test
  fun guest_storeAnswersWithNoPriceForTheCard_isOfferedNothing() =
    test {
      membership = FakeMembershipRepository(knownPrices = StorePrices())

      assertNull(done().offer)
    }

  @Test
  fun member_isOfferedNothing() =
    test {
      membership = FakeMembershipRepository(Member)

      assertNull(done().offer)
    }

  @Test
  fun member_withAMemberPromo_isOfferedItsTarget() =
    test {
      membership = FakeMembershipRepository(Member)
      config.config.value = OwnAfterCopy

      assertEquals(CopyOffer(StoreTarget.OwnTheStore, price = null, member = true), done().offer)
    }

  @Test
  fun closedStore_offersNothing() =
    test {
      membership = FakeMembershipRepository(storeOpen = false)

      assertNull(done().offer)
    }

  @Test
  fun guest_whoJoins_isOfferedNothing() =
    test {
      val model = done()
      assertEquals(StoreTarget.Card, model.offer?.target)

      membership.standing.value = Member
      runCurrent()

      assertNull(model.offer)
    }

  @Test
  fun member_whenANewDocumentArrives_isOfferedItsPromo() =
    test {
      membership = FakeMembershipRepository(Member)
      val model = done()
      assertNull(model.offer)

      config.config.value = OwnAfterCopy
      runCurrent()

      assertEquals(StoreTarget.OwnTheStore, model.offer?.target)
    }

  @Test
  fun openOffer_opensItsTarget() =
    test {
      val model = done()
      val events = mutableListOf<Event>()
      backgroundScope.launch { model.events.collect { events += it } }
      runCurrent()

      model.openOffer()
      runCurrent()

      assertEquals(listOf<Event>(Event.OpenOffer(StoreTarget.Card)), events)
    }

  @Test
  fun openOffer_countsTheStoreOpenedFromTheOffer() =
    test {
      val model = done()

      model.openOffer()

      assertEquals(listOf(AnalyticsEvent.StoreOpened(StoreDoor.DoneOffer)), analytics.all<AnalyticsEvent.StoreOpened>())
      assertEquals(emptyList(), analytics.all<AnalyticsEvent.PromoTapped>())
    }

  @Test
  fun openOffer_aPromo_countsItTapped() =
    test {
      membership = FakeMembershipRepository(Member)
      config.config.value = OwnAfterCopy
      val model = done()

      model.openOffer()

      assertEquals(
        listOf(AnalyticsEvent.PromoTapped("own-after-copy", Placement.CopyReady.key)),
        analytics.all<AnalyticsEvent.PromoTapped>(),
      )
    }

  @Test
  fun done_withAPromo_countsItShownOnce() =
    test {
      membership = FakeMembershipRepository(Member)
      config.config.value = OwnAfterCopy
      val model = done()

      model.offerInView()
      model.offerInView()

      assertEquals(
        listOf(AnalyticsEvent.PromoShown("own-after-copy", Placement.CopyReady.key)),
        analytics.all<AnalyticsEvent.PromoShown>(),
      )
    }

  @Test
  fun done_withAPromoNotYetInView_countsNothingShown() =
    test {
      membership = FakeMembershipRepository(Member)
      config.config.value = OwnAfterCopy
      done()

      assertEquals(emptyList(), analytics.all<AnalyticsEvent.PromoShown>())
    }

  @Test
  fun done_withNoPromo_countsNothingShown() =
    test {
      done().offerInView()

      assertEquals(emptyList(), analytics.all<AnalyticsEvent.PromoShown>())
    }

  @Test
  fun guest_beforeTheDocumentIsRead_isOfferedNothingUntilItIs() =
    test {
      config = FakeRemoteConfigRepository(initial = null)
      val model = done()
      assertNull(model.offer)

      config.config.value = RemoteConfig()
      runCurrent()

      assertEquals(StoreTarget.Card, model.offer?.target)
    }

  @Test
  fun guest_beforeWhatWasPutAwayIsRead_isOfferedNothingUntilItIs() =
    test {
      display = FakeStoreDisplayRepository(initial = null)
      val model = done()
      assertNull(model.offer)

      display.state.value = StoreDisplayState()
      runCurrent()

      assertEquals(StoreTarget.Card, model.offer?.target)
    }

  @Test
  fun guest_beforeTheStoredStandingIsRead_isOfferedNothingUntilItIs() =
    test {
      membership.standingRead.value = false
      val model = done()
      assertNull(model.offer)

      membership.standingRead.value = true
      runCurrent()

      assertEquals(StoreTarget.Card, model.offer?.target)
    }

  @Test
  fun member_aPromoThatBeganWhileTheCopyWasMade_isOfferedWhenItIsDone() =
    test {
      membership = FakeMembershipRepository(Member)
      config.config.value = OwnAfterCopy.startingAt(Now + 1.hours)

      val model = done { clock.now = Now + 2.hours }

      assertEquals(StoreTarget.OwnTheStore, model.offer?.target)
    }
}

private fun RemoteConfig.startingAt(from: Instant) =
  copy(
    store =
      store.copy(
        promos =
          store.promos.map {
            it.copy(from = from)
          },
      ),
  )
