package com.pocketvcr.feature.export.ui

import com.pocketvcr.core.domain.config.FakeRemoteConfigRepository
import com.pocketvcr.core.domain.config.FakeStoreDisplayRepository
import com.pocketvcr.core.domain.export.ExportQuality
import com.pocketvcr.core.domain.export.ExportState
import com.pocketvcr.core.domain.export.FakeExportSession
import com.pocketvcr.core.domain.export.FakeExportSources
import com.pocketvcr.core.domain.export.OnScreenText
import com.pocketvcr.core.domain.membership.FakeMembershipRepository
import com.pocketvcr.core.domain.membership.Gate
import com.pocketvcr.core.domain.membership.GuestLimits
import com.pocketvcr.core.domain.membership.Standing
import com.pocketvcr.core.domain.review.FakeReviewPrompter
import com.pocketvcr.core.domain.settings.FakeSettingsRepository
import com.pocketvcr.core.domain.tape.FakeTapeRepository
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.domain.tape.addVideo
import com.pocketvcr.core.platform.files.Destination
import com.pocketvcr.core.platform.files.FakeVideoAccess
import com.pocketvcr.core.platform.files.FakeVideoDownloads
import com.pocketvcr.core.platform.files.FreeSpace
import com.pocketvcr.core.platform.files.SaveResult
import com.pocketvcr.core.platform.media.BlankImageBitmap
import com.pocketvcr.core.platform.media.FakeExportPreviewer
import com.pocketvcr.core.platform.media.FakeTapeExporter
import com.pocketvcr.core.platform.media.FakeVideoProber
import com.pocketvcr.core.platform.media.FakeVideoThumbnailer
import com.pocketvcr.core.platform.media.Thumbnail
import com.pocketvcr.core.platform.media.ThumbnailOutcome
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
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes

private val Video = VideoRef.File("holiday.mp4")

@OptIn(ExperimentalCoroutinesApi::class)
class ExportModelTest {
  private val dispatcher = StandardTestDispatcher()
  private val repository = FakeTapeRepository()
  private val exporter = FakeTapeExporter().also { it.frameHeight = 1080 }
  private val access = FakeVideoAccess()
  private val sources = FakeExportSources()
  private val prober = FakeVideoProber()
  private val settleFrame = DefaultSettleFrame(repository, prober, FakeVideoDownloads())
  private val session = FakeExportSession()
  private val previewer = FakeExportPreviewer()
  private val thumbnailer = FakeVideoThumbnailer()
  private var membership = FakeMembershipRepository(Standing(hasCard = true))
  private var free: Long? = null
  private val reviews = FakeReviewPrompter()

  @BeforeTest
  fun setUp() = Dispatchers.setMain(dispatcher)

  @AfterTest
  fun tearDown() = Dispatchers.resetMain()

  private fun test(body: suspend TestScope.() -> Unit) = runTest(dispatcher) { body() }

  private fun build(): ExportModel {
    val settings = FakeSettingsRepository()
    return ExportModel(
      repository,
      settings,
      session,
      membership,
      DefaultPlanExport(settleFrame, DefaultTapeAvailability(access), settings, sources, exporter, FreeSpace { free }),
      DefaultPreviewExport(sources, previewer, thumbnailer),
      DefaultReadDisplay(FakeRemoteConfigRepository(), FakeStoreDisplayRepository(), membership, Clock.System),
      reviews,
    )
  }

  private suspend fun TestScope.model(tape: TapeId? = null): ExportModel {
    val id = tape ?: repository.addVideo(Video, 3.minutes).id
    return build().also {
      it.open(id)
      runCurrent()
    }
  }

  private fun TestScope.eventsOf(model: ExportModel): List<Event> {
    val events = mutableListOf<Event>()
    backgroundScope.launch { model.events.collect { events += it } }
    return events
  }

  private fun ExportModel.options(): Step.Options = assertIs<Step.Options>(state.value.step)

  @Test
  fun sourceIs720p_offers480And720Only() =
    test {
      exporter.frameHeight = 720

      val options = model().options()

      assertEquals(listOf(ExportQuality.P480, ExportQuality.P720), options.offered)
      assertEquals(ExportQuality.P720, options.quality)
    }

  @Test
  fun start_withTooLittleSpace_isDisabled() =
    test {
      exporter.estimate = 500_000_000L
      free = 100_000_000L

      val options = model().options()

      assertEquals(false, options.enoughSpace)
      assertEquals(false, options.canStart)
    }

  @Test
  fun start_withUnknownSpace_isEnabled() =
    test {
      exporter.estimate = 500_000_000L
      free = null

      val options = model().options()

      assertEquals(null, options.enoughSpace)
      assertTrue(options.canStart)
    }

  @Test
  fun back_duringProgress_doesNotCancel() =
    test {
      val model = model()
      val events = eventsOf(model)
      model.start()
      runCurrent()
      assertIs<Step.Progress>(model.state.value.step)

      model.back()
      runCurrent()

      assertEquals(0, session.cancels)
      assertEquals(0, session.discards)
      assertEquals(listOf<Event>(Event.Close), events)
    }

  @Test
  fun done_choicesSayTheSizeTheCopyCameOutAt() =
    test {
      val model = model()
      val tape = model.state.value.tape!!
      session.current.value = ExportState.Finished(tape.id, VideoRef.File("out.mp4"), "holiday", bytes = 2_900_000L)
      runCurrent()

      assertEquals(2_900_000L, assertIs<Step.Done>(model.state.value.step).choices.bytes)
    }

  @Test
  fun back_whenDone_discardsTheFile() =
    test {
      val model = model()
      val tape = model.state.value.tape!!
      session.current.value = ExportState.Finished(tape.id, VideoRef.File("out.mp4"), "holiday")
      runCurrent()
      assertIs<Step.Done>(model.state.value.step)

      model.back()

      assertEquals(1, session.discards)
    }

  @Test
  fun anotherTapeExporting_disablesStart() =
    test {
      session.current.value = ExportState.Running(TapeId("other"), fraction = 0.2f, remaining = null)

      val options = model().options()

      assertTrue(options.anotherTapeExporting)
      assertEquals(false, options.canStart)
    }

  @Test
  fun tapeThatIsGone_closesTheScreen() =
    test {
      val model =
        build()
      val events = eventsOf(model)

      model.open(TapeId("gone"))
      runCurrent()

      assertEquals(listOf<Event>(Event.Close), events)
    }

  @Test
  fun save_toGallery_reportsTheResult() =
    test {
      val model = model()
      val events = eventsOf(model)

      model.saved(Destination.Gallery, SaveResult.Saved)
      runCurrent()

      assertEquals(listOf<Event>(Event.Saved(Destination.Gallery, SaveResult.Saved)), events)
    }

  @Test
  fun saved_toTheGalleryOrAFile_countsTowardTheReviewPrompt() =
    test {
      val model = model()

      model.saved(Destination.Gallery, SaveResult.Saved)
      model.saved(Destination.File, SaveResult.Saved)

      assertEquals(listOf(true, true), reviews.saves)
    }

  @Test
  fun saved_sharedCancelledOrFailed_doesNotCount() =
    test {
      val model = model()

      model.saved(Destination.Share, SaveResult.Saved)
      model.saved(Destination.Download, SaveResult.Saved)
      model.saved(Destination.Gallery, SaveResult.Cancelled)
      model.saved(Destination.File, SaveResult.Failed(reason = null))

      assertEquals(emptyList(), reviews.saves)
    }

  @Test
  fun back_tellsTheReviewPromptTheScreenWasLeft() =
    test {
      val model = model()

      model.back()

      assertEquals(1, reviews.closes)
    }

  @Test
  fun saved_afterTheScreenWasLeft_countsButIsNotOnScreen() =
    test {
      val model = model()
      session.current.value =
        ExportState.Finished(
          model.state.value.tape!!
            .id,
          VideoRef.File("out.mp4"),
          "holiday",
        )
      runCurrent()
      model.save()

      model.back()
      model.saved(Destination.Gallery, SaveResult.Saved)

      assertEquals(listOf(false), reviews.saves)
    }

  @Test
  fun back_whileASaveRuns_keepsTheFileUntilItReports() =
    test {
      val model = model()
      session.current.value =
        ExportState.Finished(
          model.state.value.tape!!
            .id,
          VideoRef.File("out.mp4"),
          "holiday",
        )
      runCurrent()
      model.save()

      model.back()
      assertEquals(0, session.discards)

      model.saved(Destination.Share, SaveResult.Saved)
      assertEquals(1, session.discards)
    }

  @Test
  fun quality_whenChanged_asksForANewEstimate() =
    test {
      val model = model()

      model.setQuality(ExportQuality.P480)
      runCurrent()

      assertEquals(ExportQuality.P480, exporter.estimates.last().quality)
    }

  @Test
  fun rename_onTheOptions_opensTheLabelMaker() =
    test {
      val model = model()
      val events = eventsOf(model)

      model.rename()
      runCurrent()

      assertEquals(
        listOf<Event>(
          Event.Rename(
            model.state.value.tape!!
              .id,
          ),
        ),
        events,
      )
    }

  @Test
  fun rename_whileTheCopyRuns_doesNothing() =
    test {
      val model = model()
      val events = eventsOf(model)
      model.start()
      runCurrent()

      model.rename()
      runCurrent()

      assertEquals(emptyList(), events)
    }

  @Test
  fun tapeRenamedElsewhere_showsTheNewName() =
    test {
      val model = model()
      val tape = model.state.value.tape!!

      repository.rename(tape.id, "Lake weekend")
      runCurrent()

      assertEquals(
        "Lake weekend",
        model.state.value.tape
          ?.name,
      )
    }

  @Test
  fun preview_whenOpened_isRenderedForEveryTextChoiceAtTheLabelMoment() =
    test {
      previewer.draws = true

      val model = model()

      assertEquals(
        listOf(OnScreenText.Off, OnScreenText.PlayAndCounter),
        previewer.requests.map { it.text }.take(2),
      )
      assertEquals(TextChoice.entries.size, previewer.requests.size)
      assertTrue(previewer.requests.all { it.at == 3.minutes / 10 })
      assertNotNull(model.options().preview)
      model.setText(TextChoice.DateStamp)
      assertNotNull(model.options().preview)
    }

  @Test
  fun preview_thatCannotBeRendered_showsTheVideosThumbnail() =
    test {
      val thumbnail = BlankImageBitmap()
      thumbnailer.outcome = ThumbnailOutcome.Made(Thumbnail(thumbnail) {})

      val model = model()

      assertEquals(thumbnail, model.options().preview)
      assertEquals(1, thumbnailer.requests.size)
      assertEquals(3.minutes / 10, thumbnailer.requests.single().at)
    }

  @Test
  fun preview_withNoFrameAndNoThumbnail_staysEmpty() =
    test {
      assertNull(model().options().preview)
    }

  @Test
  fun openedWhileItsCopyRuns_listsTheChoicesTheCopyWasStartedWith() =
    test {
      val first = model()
      val tape = first.state.value.tape!!
      first.setQuality(ExportQuality.P480)
      first.setText(TextChoice.PlayAndCounter)
      first.start()
      runCurrent()

      val progress = assertIs<Step.Progress>(model(tape.id).state.value.step)

      assertEquals(ExportQuality.P480, progress.choices.quality)
      assertEquals(TextChoice.PlayAndCounter, progress.choices.text)
    }

  private fun guest() {
    membership.standing.value = Standing()
  }

  @Test
  fun quality_forAGuest_locks1080pAndStartsAtTheLargestThatIsOpen() =
    test {
      guest()

      val options = model().options()

      assertEquals(ExportQuality.entries, options.offered)
      assertEquals(setOf(ExportQuality.P1080), options.locked)
      assertEquals(GuestLimits.MaxQuality, options.quality)
      assertTrue(options.askAboutWatermark)
    }

  @Test
  fun quality_forAGuestWithASmallVideo_locksNothing() =
    test {
      guest()
      exporter.frameHeight = 480

      val options = model().options()

      assertTrue(options.locked.isEmpty())
      assertEquals(ExportQuality.P480, options.quality)
    }

  @Test
  fun quality_forAMember_locksNothingAndHasNoWatermark() =
    test {
      val options = model().options()

      assertTrue(options.locked.isEmpty())
      assertEquals(ExportQuality.P1080, options.quality)
      assertFalse(options.askAboutWatermark)
    }

  @Test
  fun setQuality_aLockedOne_opensTheGateAndChangesNothing() =
    test {
      guest()
      val model = model()
      val events = eventsOf(model)
      val estimates = exporter.estimates.size

      model.setQuality(ExportQuality.P1080)
      runCurrent()

      assertEquals(listOf<Event>(Event.OpenGate(Gate.Quality)), events)
      assertEquals(GuestLimits.MaxQuality, model.options().quality)
      assertEquals(estimates, exporter.estimates.size)
    }

  @Test
  fun askAboutWatermark_forAGuest_opensTheGate() =
    test {
      guest()
      val model = model()
      val events = eventsOf(model)

      model.askAboutWatermark()
      runCurrent()

      assertEquals(listOf<Event>(Event.OpenGate(Gate.Watermark)), events)
    }

  @Test
  fun start_forAGuest_asksForAWatermarkedCopyAtTheOpenQuality() =
    test {
      guest()
      val model = model()

      model.start()
      runCurrent()

      val request = session.started.single()
      assertTrue(request.watermark)
      assertEquals(GuestLimits.MaxQuality, request.quality)
    }

  @Test
  fun options_forAGuestWhereTheStoreIsClosed_offerOnlyTheOpenQualitiesAndNoWatermarkRow() =
    test {
      membership = FakeMembershipRepository(Standing(), storeOpen = false)
      val model = model()

      val options = model.options()
      assertEquals(ExportQuality.entries.filter { it.heightPx <= GuestLimits.MaxQuality.heightPx }, options.offered)
      assertTrue(options.locked.isEmpty())
      assertEquals(GuestLimits.MaxQuality, options.quality)
      assertFalse(options.askAboutWatermark)

      // Nothing can be bought, so neither a locked quality nor the watermark opens a gate.
      val events = eventsOf(model)
      model.setQuality(ExportQuality.P1080)
      model.askAboutWatermark()
      runCurrent()
      assertTrue(events.isEmpty())
      assertEquals(GuestLimits.MaxQuality, model.options().quality)

      // The copy itself still has the watermark.
      model.start()
      runCurrent()
      assertTrue(session.started.single().watermark)
    }

  @Test
  fun start_forAMember_asksForACleanCopy() =
    test {
      val model = model()

      model.start()
      runCurrent()
      assertFalse(session.started.single().watermark)
    }

  @Test
  fun start_asksForACopyDatedAsTheTapeIs() =
    test {
      val model = model()

      model.start()
      runCurrent()

      assertEquals(repository.current.single().shotAt, session.started.single().date)
    }

  @Test
  fun preview_forAGuest_isRenderedWithTheWatermark() =
    test {
      guest()
      previewer.draws = true

      model()

      assertTrue(previewer.requests.all { it.watermark })
    }

  @Test
  fun joining_whileTheScreenIsOpen_unlocksTakesTheWantedQualityAndRendersCleanPreviews() =
    test {
      guest()
      previewer.draws = true
      val model = model()
      model.setQuality(ExportQuality.P1080)
      runCurrent()
      val rendered = previewer.requests.size

      membership.standing.value = Standing(hasCard = true)
      runCurrent()

      val options = model.options()
      assertTrue(options.locked.isEmpty())
      assertFalse(options.askAboutWatermark)
      assertEquals(ExportQuality.P1080, options.quality)
      assertEquals(ExportQuality.P1080, exporter.estimates.last().quality)
      val again = previewer.requests.drop(rendered)
      assertEquals(TextChoice.entries.size, again.size)
      assertTrue(again.none { it.watermark })
      assertNotNull(options.preview)
    }

  @Test
  fun joining_withoutHavingAskedFor1080p_keepsTheQualityChosen() =
    test {
      guest()
      val model = model()
      model.setQuality(ExportQuality.P480)
      runCurrent()

      membership.standing.value = Standing(hasCard = true)
      runCurrent()

      assertEquals(ExportQuality.P480, model.options().quality)
    }

  @Test
  fun aRefund_whileTheScreenIsOpen_dropsToTheLargestOpenQuality() =
    test {
      val model = model()

      guest()
      runCurrent()

      assertEquals(GuestLimits.MaxQuality, model.options().quality)
      assertEquals(setOf(ExportQuality.P1080), model.options().locked)
    }
}
