package com.pocketvcr.feature.export.ui

import com.pocketvcr.core.SetClock
import com.pocketvcr.core.domain.config.FakeRemoteConfigRepository
import com.pocketvcr.core.domain.config.FakeStoreDisplayRepository
import com.pocketvcr.core.domain.config.Placement
import com.pocketvcr.core.domain.config.Promo
import com.pocketvcr.core.domain.config.PromoId
import com.pocketvcr.core.domain.config.RemoteConfig
import com.pocketvcr.core.domain.config.StoreDisplay
import com.pocketvcr.core.domain.config.StoreDisplayState
import com.pocketvcr.core.domain.config.StoreTarget
import com.pocketvcr.core.domain.export.ExportState
import com.pocketvcr.core.domain.export.FakeExportSession
import com.pocketvcr.core.domain.export.FakeExportSources
import com.pocketvcr.core.domain.membership.FakeMembershipRepository
import com.pocketvcr.core.domain.membership.Standing
import com.pocketvcr.core.domain.membership.StorePrices
import com.pocketvcr.core.domain.review.FakeReviewPrompter
import com.pocketvcr.core.domain.settings.FakeSettingsRepository
import com.pocketvcr.core.domain.store.DisplayPrice
import com.pocketvcr.core.domain.store.StoreItem
import com.pocketvcr.core.domain.tape.FakeTapeRepository
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.domain.tape.addVideo
import com.pocketvcr.core.platform.files.FakeVideoAccess
import com.pocketvcr.core.platform.files.FakeVideoDownloads
import com.pocketvcr.core.platform.files.FreeSpace
import com.pocketvcr.core.platform.media.FakeExportPreviewer
import com.pocketvcr.core.platform.media.FakeTapeExporter
import com.pocketvcr.core.platform.media.FakeVideoProber
import com.pocketvcr.core.platform.media.FakeVideoThumbnailer
import com.pocketvcr.feature.config.domain.DefaultReadDisplay
import com.pocketvcr.feature.export.domain.DefaultPlanExport
import com.pocketvcr.feature.export.domain.DefaultPreviewExport
import com.pocketvcr.feature.export.ui.ExportModel.Event
import com.pocketvcr.feature.export.ui.ExportModel.Step
import com.pocketvcr.feature.library.domain.DefaultSettleFrame
import com.pocketvcr.feature.library.domain.DefaultTapeAvailability
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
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

/** The offer on the done step (screens.md section 9). */
@OptIn(ExperimentalCoroutinesApi::class)
class ExportModelOfferTest {
  private val dispatcher = StandardTestDispatcher()
  private val repository = FakeTapeRepository()
  private val exporter = FakeTapeExporter().also { it.frameHeight = 1080 }
  private val sources = FakeExportSources()
  private val session = FakeExportSession()
  private var config = FakeRemoteConfigRepository()
  private var display = FakeStoreDisplayRepository()
  private var membership = FakeMembershipRepository()
  private val clock = SetClock(Now)

  @BeforeTest
  fun setUp() = Dispatchers.setMain(dispatcher)

  @AfterTest
  fun tearDown() = Dispatchers.resetMain()

  private fun test(body: suspend TestScope.() -> Unit) = runTest(dispatcher) { body() }

  /** A model whose copy is done, after [meanwhile] has happened while it was being made. */
  private suspend fun TestScope.done(meanwhile: () -> Unit = {}): ExportModel {
    val settings = FakeSettingsRepository()
    val settleFrame = DefaultSettleFrame(repository, FakeVideoProber(), FakeVideoDownloads())
    val model =
      ExportModel(
        repository,
        settings,
        session,
        membership,
        DefaultPlanExport(
          settleFrame,
          DefaultTapeAvailability(
            FakeVideoAccess(),
          ),
          settings,
          sources,
          exporter,
          FreeSpace {
            null
          },
        ),
        DefaultPreviewExport(sources, FakeExportPreviewer(), FakeVideoThumbnailer()),
        DefaultReadDisplay(config, display, membership, clock),
        FakeReviewPrompter(),
      )
    val tape = repository.addVideo(VideoRef.File("holiday.mp4"), 3.minutes)
    model.open(tape.id)
    runCurrent()
    meanwhile()
    session.current.value = ExportState.Finished(tape.id, VideoRef.File("out.mp4"), "holiday")
    runCurrent()
    return model
  }

  private val ExportModel.offer: CopyOffer?
    get() = assertIs<Step.Done>(state.value.step).offer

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
