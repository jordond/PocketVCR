package com.pocketvcr.feature.export.ui

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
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
import com.pocketvcr.core.model.export.ClockField
import com.pocketvcr.core.model.export.ExportQuality
import com.pocketvcr.core.model.export.ExportState
import com.pocketvcr.core.model.export.OnScreenText
import com.pocketvcr.core.model.look.PictureShape
import com.pocketvcr.core.model.look.VhsLook
import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.membership.Gate
import com.pocketvcr.core.model.membership.GuestLimits
import com.pocketvcr.core.model.membership.Standing
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.export.SaveDestination
import com.pocketvcr.core.platform.export.SaveOutcome
import com.pocketvcr.core.platform.media.BlankImageBitmap
import com.pocketvcr.core.platform.media.FakeExportPreviewer
import com.pocketvcr.core.platform.media.FakeTapeExporter
import com.pocketvcr.core.platform.media.FakeTapePlayer
import com.pocketvcr.core.platform.media.FakeVideoProber
import com.pocketvcr.core.platform.media.FakeVideoThumbnailer
import com.pocketvcr.core.platform.media.TapePlayerEvent
import com.pocketvcr.core.platform.media.TapePlayerFactory
import com.pocketvcr.core.platform.media.ThumbnailOutcome
import com.pocketvcr.core.platform.media.VideoThumbnail
import com.pocketvcr.core.platform.media.copies.FakeTapeCopies
import com.pocketvcr.core.platform.share.StoryLimit
import com.pocketvcr.core.platform.storage.FreeSpace
import com.pocketvcr.core.platform.video.FakeVideoAccess
import com.pocketvcr.core.platform.video.FakeVideoDownloads
import com.pocketvcr.feature.export.ui.ExportModel.Event
import com.pocketvcr.feature.export.ui.ExportStep
import com.pocketvcr.testing.ModelTest
import com.pocketvcr.testing.collected
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

private val Video = VideoRef.File("holiday.mp4")

class ExportModelTest : ModelTest() {
  private val gates = GateRequests()
  private val repository = FakeTapeRepository()
  private val exporter = FakeTapeExporter().also { it.frameHeight = 1080 }
  private val access = FakeVideoAccess()
  private val inputs = FakeExportInputs()
  private val prober = FakeVideoProber()
  private val settleFrame = DefaultSettleFrame(repository, prober, FakeVideoDownloads())
  private val session = FakeExportSession()
  private val previewer = FakeExportPreviewer()
  private val thumbnailer = FakeVideoThumbnailer()
  private var membership = FakeMembershipRepository(Standing(hasCard = true))
  private var free: Long? = null
  private val reviews = FakeReviewPrompter()
  private val analytics = FakeAnalytics()
  private val settings = FakeSettingsRepository()
  private val player = FakeTapePlayer()

  private fun build(tape: TapeId): ExportModel =
    ExportModel(
      tape,
      repository,
      settings,
      session,
      membership,
      DefaultPlanExport(
        settleFrame,
        DefaultTapeAvailability(access, FakeTapeCopies()),
        settings,
        inputs,
        exporter,
        FreeSpace { free },
        membership,
        FakeTapeCopies(),
        FakeVideoProber(),
      ),
      DefaultPreviewExport(inputs, previewer, thumbnailer, DefaultTapeAvailability(access, FakeTapeCopies())),
      TapePlayerFactory { player },
      DefaultReadDisplay(FakeRemoteConfigRepository(), FakeStoreDisplayRepository(), membership, Clock.System),
      reviews,
      analytics,
      gates,
      appScope,
    )

  private suspend fun TestScope.model(tape: TapeId? = null): ExportModel {
    val id = tape ?: repository.addVideo(Video, 3.minutes).id
    return build(id).also {
      runCurrent()
    }
  }

  private fun ExportModel.options(): ExportStep.Options = assertIs<ExportStep.Options>(state.value.step)

  @Test
  fun togglePreview_loadsTheCopyAndPlaysIt() =
    test {
      val model = model()

      model.togglePreview()
      runCurrent()

      assertEquals(1, player.copies)
      assertTrue(player.state.value.playing)
      assertTrue(model.options().previewPlaying)
      assertFalse(model.options().previewShown)
      player.moveTo(1.seconds)
      runCurrent()
      assertTrue(model.options().previewShown)
    }

  @Test
  fun togglePreview_whilePlaying_stopsAndWindsBack() =
    test {
      val model = model()
      model.togglePreview()
      runCurrent()
      player.moveTo(5.seconds)

      model.togglePreview()
      runCurrent()

      assertFalse(player.state.value.playing)
      assertFalse(model.options().previewPlaying)
      assertEquals(0.seconds, player.positionNow)
    }

  @Test
  fun preview_runsOut_goesBackToTheStill() =
    test {
      val model = model()
      model.togglePreview()
      runCurrent()

      player.emit(TapePlayerEvent.Ended(3.minutes))
      runCurrent()

      assertFalse(model.options().previewPlaying)
      assertEquals(0.seconds, player.positionNow)
    }

  @Test
  fun setShape_whilePreviewPlays_playsTheNewCopy() =
    test {
      val model = model()
      model.togglePreview()
      runCurrent()

      model.setShape(PictureShape.Square)
      runCurrent()

      assertEquals(2, player.copies)
      assertEquals(PictureShape.Square, player.look?.shape)
      assertTrue(model.options().previewPlaying)
    }

  @Test
  fun setShape_withThePreviewStopped_loadsNothing() =
    test {
      val model = model()

      model.setShape(PictureShape.Square)
      runCurrent()

      assertEquals(0, player.copies)
    }

  @Test
  fun background_whilePreviewPlays_stopsIt() =
    test {
      val model = model()
      model.togglePreview()
      runCurrent()

      model.background()

      assertFalse(player.state.value.playing)
      assertFalse(model.options().previewPlaying)
    }

  @Test
  fun rename_whilePreviewPlays_stopsIt() =
    test {
      val model = model()
      model.togglePreview()
      runCurrent()

      model.rename()

      assertFalse(player.state.value.playing)
    }

  @Test
  fun start_whilePreviewPlays_letsGoOfTheVideos() =
    test {
      val model = model()
      model.togglePreview()
      runCurrent()
      assertNotNull(player.video)

      model.start()
      runCurrent()

      assertNull(player.video)
      assertFalse(player.state.value.playing)
    }

  @Test
  fun togglePreview_whenTheCopyCannotBeLoaded_staysOnTheStillAndSaysSo() =
    test {
      player.loadError = MediaError.Unreadable
      val model = model()
      val events = collected(model.events)

      model.togglePreview()
      runCurrent()

      assertFalse(model.options().previewPlaying)
      assertEquals(listOf<Event>(Event.PreviewFailed), events)
    }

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
      val events = collected(model.events)
      model.start()
      runCurrent()
      assertIs<ExportStep.Progress>(model.state.value.step)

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

      assertEquals(2_900_000L, assertIs<ExportStep.Done>(model.state.value.step).choices.bytes)
    }

  @Test
  fun back_whenDone_discardsTheFile() =
    test {
      val model = model()
      val tape = model.state.value.tape!!
      session.current.value = ExportState.Finished(tape.id, VideoRef.File("out.mp4"), "holiday")
      runCurrent()
      assertIs<ExportStep.Done>(model.state.value.step)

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
      val model = build(TapeId("gone"))
      val events = collected(model.events)

      runCurrent()

      assertEquals(listOf<Event>(Event.Close), events)
    }

  @Test
  fun save_toGallery_reportsTheResult() =
    test {
      val model = model()
      val events = collected(model.events)

      model.saved(SaveDestination.Gallery, SaveOutcome.Saved)
      runCurrent()

      assertEquals(listOf<Event>(Event.Saved(SaveDestination.Gallery, SaveOutcome.Saved)), events)
    }

  @Test
  fun saved_toTheGalleryOrAFile_countsTowardTheReviewPrompt() =
    test {
      val model = model()

      model.saved(SaveDestination.Gallery, SaveOutcome.Saved)
      model.saved(SaveDestination.File, SaveOutcome.Saved)

      assertEquals(listOf(true, true), reviews.saves)
    }

  @Test
  fun saved_sharedCancelledOrFailed_doesNotCount() =
    test {
      val model = model()

      model.saved(SaveDestination.Share, SaveOutcome.Saved)
      model.saved(SaveDestination.Download, SaveOutcome.Saved)
      model.saved(SaveDestination.Gallery, SaveOutcome.Cancelled)
      model.saved(SaveDestination.File, SaveOutcome.Failed(reason = null))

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
      model.save(SaveDestination.Gallery)

      model.back()
      model.saved(SaveDestination.Gallery, SaveOutcome.Saved)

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
      model.save(SaveDestination.Share)

      model.back()
      assertEquals(0, session.discards)

      model.saved(SaveDestination.Share, SaveOutcome.Saved)
      assertEquals(1, session.discards)
    }

  @Test
  fun save_onTheDoneStep_handsTheCopyToTheScreen() =
    test {
      val model = model()
      finish(model)
      val events = collected(model.events)

      model.save(SaveDestination.Gallery)
      runCurrent()

      assertEquals(listOf<Event>(Event.Save(VideoRef.File("out.mp4"), "holiday", SaveDestination.Gallery)), events)
    }

  @Test
  fun save_beforeTheCopyIsDone_handsNothing() =
    test {
      val model = model()
      val events = collected(model.events)

      model.save(SaveDestination.Gallery)
      runCurrent()

      assertEquals(emptyList(), events)
    }

  @Test
  fun saved_toTheGallery_countsACopySaved() =
    test {
      val model = model()

      model.saved(SaveDestination.Gallery, SaveOutcome.Saved)

      assertEquals(listOf<AnalyticsEvent>(AnalyticsEvent.CopySaved), analytics.events)
    }

  @Test
  fun saved_shared_countsACopyShared() =
    test {
      val model = model()

      model.saved(SaveDestination.Share, SaveOutcome.Saved)

      assertEquals(listOf<AnalyticsEvent>(AnalyticsEvent.CopyShared), analytics.events)
    }

  @Test
  fun saved_toTheGallery_marksTheCopySaved() =
    test {
      val model = model()
      finish(model)
      assertFalse(assertIs<ExportStep.Done>(model.state.value.step).saved)

      model.save(SaveDestination.Gallery)
      model.saved(SaveDestination.Gallery, SaveOutcome.Saved)

      assertTrue(assertIs<ExportStep.Done>(model.state.value.step).saved)
    }

  @Test
  fun saved_toAFileOrNotAtAll_doesNotMarkTheCopySaved() =
    test {
      val model = model()
      finish(model)

      model.saved(SaveDestination.File, SaveOutcome.Saved)
      model.saved(SaveDestination.Gallery, SaveOutcome.Cancelled)

      assertFalse(assertIs<ExportStep.Done>(model.state.value.step).saved)
    }

  @Test
  fun done_saysTheShapeAndTheLengthOfTheCopy() =
    test {
      val model = model()
      model.setShape(PictureShape.Vertical)
      runCurrent()
      finish(model)

      val done = assertIs<ExportStep.Done>(model.state.value.step)

      assertEquals(PictureShape.Vertical, done.choices.shape)
      assertEquals(9f / 16f, done.aspect)
      assertEquals(3.minutes, done.length)
    }

  @Test
  fun save_toAStory_handsTheCopyToTheScreenAndIsCountedOnce() =
    test {
      val model = model(repository.addVideo(Video, 10.seconds).id)
      finish(model)
      val events = collected(model.events)

      model.save(SaveDestination.Story)
      model.saved(SaveDestination.Story, SaveOutcome.Saved)
      runCurrent()

      assertEquals(
        listOf(
          Event.Save(VideoRef.File("out.mp4"), "holiday", SaveDestination.Story),
          Event.Saved(SaveDestination.Story, SaveOutcome.Saved),
        ),
        events,
      )
      assertEquals(listOf<AnalyticsEvent>(AnalyticsEvent.CopyStoried), analytics.events)
      assertEquals(emptyList(), reviews.saves)
    }

  @Test
  fun save_toAStory_ofACopyAStoryWouldNotTake_handsNothing() =
    test {
      val model = model()
      finish(model)
      val events = collected(model.events)
      assertEquals(StoryLimit.TooLong, assertIs<ExportStep.Done>(model.state.value.step).storyLimit)

      model.save(SaveDestination.Story)
      runCurrent()

      assertEquals(emptyList(), events)
    }

  @Test
  fun storyLimit_isTheLengthThenTheHeightThenTheSize() {
    assertNull(StoryLimit.of(20.seconds, bytes = null, heightPx = 1080))
    assertNull(StoryLimit.of(20.seconds, bytes = 50_000_000L, heightPx = 1080))
    assertEquals(StoryLimit.TooLong, StoryLimit.of(21.seconds, bytes = 1L, heightPx = 2160))
    assertEquals(StoryLimit.TooSharp, StoryLimit.of(10.seconds, bytes = 50_000_001L, heightPx = 2160))
    assertEquals(StoryLimit.TooSharp, StoryLimit.of(10.seconds, bytes = null, heightPx = 2160))
    assertEquals(StoryLimit.TooLarge, StoryLimit.of(10.seconds, bytes = 50_000_001L, heightPx = 1080))
  }

  @Test
  fun aFinished4KCopy_isNotOfferedToAStory() =
    test {
      exporter.holds4K()
      val model = model(repository.addVideo(Video, 10.seconds).id)
      model.setQuality(ExportQuality.P2160)
      runCurrent()

      finish(model)

      assertEquals(StoryLimit.TooSharp, assertIs<ExportStep.Done>(model.state.value.step).storyLimit)
    }

  @Test
  fun saved_cancelled_countsNothing() =
    test {
      val model = model()

      model.saved(SaveDestination.Gallery, SaveOutcome.Cancelled)

      assertEquals(emptyList(), analytics.events)
    }

  private fun TestScope.finish(model: ExportModel) {
    session.current.value =
      ExportState.Finished(
        model.state.value.tape!!
          .id,
        VideoRef.File("out.mp4"),
        "holiday",
      )
    runCurrent()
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
  fun shape_whenPicked_reachesTheRequestsLook() =
    test {
      val model = model()

      model.setShape(PictureShape.Vertical)
      runCurrent()
      model.start()
      runCurrent()

      assertEquals(
        PictureShape.Vertical,
        session.started
          .single()
          .look.shape,
      )
      assertEquals(
        PictureShape.Vertical,
        model.state.value.copyLook
          ?.shape,
      )
    }

  @Test
  fun shape_whenPicked_makesTheEstimateAndThePreviewsAgain() =
    test {
      previewer.draws = true
      val model = model()
      val estimates = exporter.estimates.size
      val rendered = previewer.requests.size

      model.setShape(PictureShape.Square)
      runCurrent()

      assertEquals(estimates + 1, exporter.estimates.size)
      assertEquals(
        PictureShape.Square,
        exporter.estimates
          .last()
          .look.shape,
      )
      val again = previewer.requests.drop(rendered)
      assertEquals(TextChoice.entries.size, again.size)
      assertTrue(again.all { it.look.shape == PictureShape.Square })
      assertEquals(PictureShape.Square, model.options().shape)
      assertEquals(1f, model.options().aspect)
    }

  @Test
  fun shape_whenPicked_leavesTheTapesLookAlone() =
    test {
      val model = model()
      val tape = model.state.value.tape!!

      model.setShape(PictureShape.Vertical)
      runCurrent()

      assertEquals(tape.look, repository.current.single().look)
    }

  @Test
  fun shape_thatIsNotPicked_followsTheTapesLook() =
    test {
      val tape = repository.addVideo(Video, 3.minutes)
      repository.setLook(tape.id, VhsLook(shape = PictureShape.FourByThree))

      val model = model(tape.id)
      model.start()
      runCurrent()

      assertNull(model.state.value.shape)
      assertEquals(
        PictureShape.FourByThree,
        session.started
          .single()
          .look.shape,
      )
    }

  @Test
  fun shape_pickedAgain_doesNothing() =
    test {
      val model = model()
      val estimates = exporter.estimates.size

      model.setShape(PictureShape.Original)
      runCurrent()

      assertEquals(estimates, exporter.estimates.size)
    }

  @Test
  fun shape_thatOffersFewerQualities_givesTheLargestBackWithTheShape() =
    test {
      val model = model()
      assertEquals(ExportQuality.P1080, model.options().quality)

      exporter.frameHeight = 480
      model.setShape(PictureShape.Widescreen)
      runCurrent()
      assertEquals(listOf(ExportQuality.P480), model.options().offered)
      assertEquals(ExportQuality.P480, model.options().quality)

      exporter.frameHeight = 1080
      model.setShape(PictureShape.Original)
      runCurrent()

      assertEquals(ExportQuality.P1080, model.options().quality)
    }

  @Test
  fun shape_thatOffersFewerQualities_keepsTheQualityThatWasChosen() =
    test {
      val model = model()
      model.setQuality(ExportQuality.P720)
      runCurrent()

      exporter.frameHeight = 480
      model.setShape(PictureShape.Widescreen)
      runCurrent()
      exporter.frameHeight = 1080
      model.setShape(PictureShape.Original)
      runCurrent()

      assertEquals(ExportQuality.P720, model.options().quality)
    }

  @Test
  fun start_afterACopyWasSaved_doesNotCallTheNextOneSaved() =
    test {
      val model = model()
      finish(model)
      model.saved(SaveDestination.Gallery, SaveOutcome.Saved)
      session.current.value = ExportState.Idle
      runCurrent()

      model.start()
      runCurrent()
      finish(model)

      assertFalse(assertIs<ExportStep.Done>(model.state.value.step).saved)
    }

  @Test
  fun outputSize_isTheQualityTallAndEvenWide() {
    assertEquals(OutputSize(1920, 1080), outputSize(ExportQuality.P1080, 16f / 9f))
    assertEquals(OutputSize(608, 1080), outputSize(ExportQuality.P1080, 9f / 16f))
    assertEquals(OutputSize(854, 480), outputSize(ExportQuality.P480, 16f / 9f))
  }

  @Test
  fun rename_onTheOptions_opensTheLabelMaker() =
    test {
      val model = model()
      val events = collected(model.events)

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
      val events = collected(model.events)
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
  fun preview_optionsChangedDuringARender_stopsItAtOnceAndKeepsThePicturesUntilNewOnesCome() =
    test {
      previewer.draws = true
      val model = model()
      previewer.renderTime = 1.seconds
      model.setShape(PictureShape.Square)
      runCurrent()
      val started = previewer.requests.size

      model.setShape(PictureShape.Vertical)
      runCurrent()

      assertEquals(1, previewer.cancelled)
      assertEquals(0, previewer.closed)
      advanceTimeBy(1.minutes)
      runCurrent()
      model.screenDrawsItsState()
      assertEquals(started + TextChoice.entries.size, previewer.requests.size)
      assertTrue(previewer.requests.drop(started).all { it.look.shape == PictureShape.Vertical })
      assertEquals(TextChoice.entries.size, previewer.closed)
      assertNotNull(model.options().preview)
    }

  private fun ExportModel.screenDrawsItsState() = drawnPictures.applied(state.value.pictureRound)

  @Test
  fun preview_replaced_staysOpenUntilTheScreenDrawsItNoMore() =
    test {
      previewer.draws = true
      val model = model()
      val first = model.options().preview!!
      model.drawnPictures.begin(first)

      model.setShape(PictureShape.Square)
      advanceTimeBy(1.minutes)
      assertEquals(0, previewer.closed)

      model.screenDrawsItsState()
      assertEquals(TextChoice.entries.size - 1, previewer.closed)

      model.drawnPictures.end(first)
      assertEquals(TextChoice.entries.size, previewer.closed)
    }

  @Test
  fun preview_ownTextReplacedWhileThePickedTextHasNone_keepsTheOldOwnPictureForTheFrame() =
    test {
      previewer.draws = true
      val model = model()
      model.setText(TextChoice.Own)
      previewer.renderTime = 10.seconds
      model.setShape(PictureShape.Square)
      advanceTimeBy(10.seconds + 1.milliseconds)
      model.screenDrawsItsState()
      val before = previewer.closed
      assertNotNull(model.options().preview)

      previewer.renderTime = 1.seconds
      model.setOwnTitle("Holiday")
      model.setText(TextChoice.DateStamp)
      advanceTimeBy(3.seconds)
      model.screenDrawsItsState()

      assertNull(model.options().preview)
      assertNotNull(model.state.value.previews[TextChoice.Own])
      assertEquals(before, previewer.closed)

      advanceTimeBy(1.minutes)
      model.screenDrawsItsState()
      assertNotNull(model.options().preview)
      assertEquals(before + 1, previewer.closed)
    }

  @Test
  fun cleared_closesEveryPicture() =
    test {
      previewer.draws = true
      val model = model()

      val store = ViewModelStore()
      ViewModelProvider.create(store, viewModelFactory { initializer { model } })[ExportModel::class]
      store.clear()

      assertEquals(TextChoice.entries.size, previewer.closed)
    }

  @Test
  fun preview_thatCannotBeRendered_showsTheVideosThumbnail() =
    test {
      val thumbnail = BlankImageBitmap()
      thumbnailer.outcome = ThumbnailOutcome.Made(VideoThumbnail(thumbnail) {})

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
      first.setShape(PictureShape.Square)
      runCurrent()
      first.start()
      runCurrent()

      val progress = assertIs<ExportStep.Progress>(model(tape.id).state.value.step)

      assertEquals(PictureShape.Square, progress.choices.shape)
      assertEquals(1f, progress.aspect)
      assertEquals(ExportQuality.P480, progress.choices.quality)
      assertEquals(TextChoice.PlayAndCounter, progress.choices.text)
    }

  private fun guest() {
    membership.standing.value = Standing()
  }

  @Test
  fun quality_forAGuestWithA4KVideo_locks4KAndStartsAtTheLargestThatIsOpen() =
    test {
      guest()
      exporter.holds4K()

      val options = model().options()

      assertEquals(ExportQuality.entries, options.offered)
      assertEquals(setOf(ExportQuality.P2160), options.locked)
      assertEquals(ExportQuality.P1080, options.quality)
      assertTrue(options.askAboutWatermark)
    }

  @Test
  fun quality_forAGuestWithA1080pVideo_locksNothingAndStartsAt1080p() =
    test {
      guest()

      val options = model().options()

      assertEquals(ExportQuality.UpTo1080, options.offered)
      assertTrue(options.locked.isEmpty())
      assertEquals(ExportQuality.P1080, options.quality)
      assertTrue(options.askAboutWatermark)
    }

  @Test
  fun quality_forAMemberWithA4KVideo_offers4KAndStartsAt1080p() =
    test {
      exporter.holds4K()

      val options = model().options()

      assertEquals(ExportQuality.entries, options.offered)
      assertTrue(options.locked.isEmpty())
      assertEquals(ExportQuality.P1080, options.quality)
    }

  @Test
  fun setQuality_4KForAMember_isTaken() =
    test {
      exporter.holds4K()
      val model = model()

      model.setQuality(ExportQuality.P2160)
      runCurrent()

      assertEquals(ExportQuality.P2160, model.options().quality)
      assertEquals(OutputSize(3840, 2160), model.options().output)
      assertEquals(ExportQuality.P2160, exporter.estimates.last().quality)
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
      exporter.holds4K()
      val model = model()
      val events = collected(model.events)
      val requested = collected(gates.requests.map { listOf(it.gate) })
      val estimates = exporter.estimates.size

      model.setQuality(ExportQuality.P2160)
      runCurrent()

      assertEquals(listOf(Gate.Quality), requested)
      assertTrue(events.isEmpty())
      assertEquals(GuestLimits.MaxQuality, model.options().quality)
      assertEquals(estimates, exporter.estimates.size)
    }

  @Test
  fun askAboutWatermark_forAGuest_opensTheGate() =
    test {
      guest()
      val model = model()
      val events = collected(model.events)
      val requested = collected(gates.requests.map { listOf(it.gate) })

      model.askAboutWatermark()
      runCurrent()

      assertEquals(listOf(Gate.Watermark), requested)
      assertTrue(events.isEmpty())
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
      exporter.holds4K()
      val model = model()

      val options = model.options()
      assertEquals(ExportQuality.entries.filter { it.heightPx <= GuestLimits.MaxQuality.heightPx }, options.offered)
      assertTrue(options.locked.isEmpty())
      assertEquals(GuestLimits.MaxQuality, options.quality)
      assertFalse(options.askAboutWatermark)
      // 4K cannot be had here, so the encoder is never asked about it.
      assertTrue(exporter.heightsAsked.isEmpty())

      // Nothing can be bought, so neither a quality that is not shown nor the watermark opens a gate.
      val events = collected(model.events)
      val requested = collected(gates.requests.map { listOf(it.gate) })
      model.setQuality(ExportQuality.P2160)
      model.askAboutWatermark()
      runCurrent()
      assertTrue(events.isEmpty())
      assertTrue(requested.isEmpty())
      assertEquals(GuestLimits.MaxQuality, model.options().quality)

      // The copy itself still has the watermark.
      model.start()
      runCurrent()
      assertTrue(session.started.single().watermark)
    }

  @Test
  fun aRefund_whereTheStoreIsClosed_hidesTheQualityOnlyAMemberHas() =
    test {
      membership = FakeMembershipRepository(Standing(hasCard = true), storeOpen = false)
      exporter.holds4K()
      val model = model()
      assertEquals(ExportQuality.entries, model.options().offered)
      model.setQuality(ExportQuality.P2160)
      runCurrent()

      guest()
      runCurrent()

      assertEquals(ExportQuality.UpTo1080, model.options().offered)
      assertTrue(model.options().locked.isEmpty())
      assertEquals(ExportQuality.P1080, model.options().quality)
    }

  @Test
  fun aRefund_thenAShape_doesNotBringTheLockedQualityBack() =
    test {
      exporter.holds4K()
      val model = model()
      model.setQuality(ExportQuality.P2160)
      runCurrent()
      guest()
      runCurrent()

      model.setShape(PictureShape.FourByThree)
      runCurrent()

      assertEquals(ExportQuality.P1080, model.options().quality)
      assertEquals(setOf(ExportQuality.P2160), model.options().locked)
      model.start()
      runCurrent()
      assertEquals(ExportQuality.P1080, session.started.single().quality)
    }

  @Test
  fun aFinished4KCopy_afterARefund_isStillCalled4KAndKeptFromAStory() =
    test {
      exporter.holds4K()
      val model = model(repository.addVideo(Video, 10.seconds).id)
      model.setQuality(ExportQuality.P2160)
      runCurrent()
      model.start()
      runCurrent()
      finish(model)

      guest()
      runCurrent()

      val done = assertIs<ExportStep.Done>(model.state.value.step)
      assertEquals(ExportQuality.P2160, done.choices.quality)
      assertEquals(StoryLimit.TooSharp, done.storyLimit)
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
      exporter.holds4K()
      previewer.draws = true
      val model = model()
      model.setQuality(ExportQuality.P2160)
      runCurrent()
      val rendered = previewer.requests.size

      membership.standing.value = Standing(hasCard = true)
      runCurrent()

      val options = model.options()
      assertTrue(options.locked.isEmpty())
      assertFalse(options.askAboutWatermark)
      assertEquals(ExportQuality.P2160, options.quality)
      assertEquals(ExportQuality.P2160, exporter.estimates.last().quality)
      val again = previewer.requests.drop(rendered)
      assertEquals(TextChoice.entries.size, again.size)
      assertTrue(again.none { it.watermark })
      assertNotNull(options.preview)
    }

  @Test
  fun joining_from4KsGate_keeps4KWhenAShapeIsPickedAfter() =
    test {
      guest()
      exporter.holds4K()
      val model = model()
      model.setQuality(ExportQuality.P2160)
      runCurrent()
      membership.standing.value = Standing(hasCard = true)
      runCurrent()

      model.setShape(PictureShape.FourByThree)
      runCurrent()

      assertEquals(ExportQuality.P2160, model.options().quality)
    }

  @Test
  fun joining_withA4KVideoAndNoQualityAskedFor_staysAt1080p() =
    test {
      guest()
      exporter.holds4K()
      val model = model()

      membership.standing.value = Standing(hasCard = true)
      runCurrent()

      assertEquals(ExportQuality.P1080, model.options().quality)
      assertTrue(model.options().locked.isEmpty())
    }

  @Test
  fun joining_withoutHavingAskedFor4K_keepsTheQualityChosen() =
    test {
      guest()
      exporter.holds4K()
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
      exporter.holds4K()
      val model = model()
      model.setQuality(ExportQuality.P2160)
      runCurrent()

      guest()
      runCurrent()

      assertEquals(GuestLimits.MaxQuality, model.options().quality)
      assertEquals(setOf(ExportQuality.P2160), model.options().locked)
    }

  @Test
  fun texts_forAGuestWhereTheStoreIsOpen_listOwnTextLocked() =
    test {
      guest()

      val options = model().options()

      assertEquals(TextChoice.entries, options.texts)
      assertEquals(setOf(TextChoice.Own), options.lockedTexts)
    }

  @Test
  fun texts_forAGuestWhereTheStoreIsClosed_leaveOwnTextOut() =
    test {
      membership = FakeMembershipRepository(Standing(), storeOpen = false)

      val options = model().options()

      assertFalse(TextChoice.Own in options.texts)
      assertTrue(options.lockedTexts.isEmpty())
    }

  @Test
  fun previews_forAGuestWhereTheStoreIsClosed_leaveOwnTextOut() =
    test {
      membership = FakeMembershipRepository(Standing(), storeOpen = false)
      previewer.draws = true

      model()

      assertTrue(previewer.requests.isNotEmpty())
      assertTrue(previewer.requests.none { it.text is OnScreenText.Own })
    }

  @Test
  fun texts_forAMember_listOwnTextOpen() =
    test {
      val options = model().options()

      assertEquals(TextChoice.entries, options.texts)
      assertTrue(options.lockedTexts.isEmpty())
    }

  @Test
  fun setText_ownByAGuest_opensTheGateAndKeepsTheChoice() =
    test {
      guest()
      val model = model()
      val requested = collected(gates.requests.map { listOf(it.gate) })

      model.setText(TextChoice.Own)
      runCurrent()

      assertEquals(listOf(Gate.Text), requested)
      assertEquals(TextChoice.Off, model.options().text)
    }

  @Test
  fun joining_fromTheOwnTextGate_takesOwnText() =
    test {
      guest()
      val model = model()
      model.setText(TextChoice.Own)
      runCurrent()

      membership.standing.value = Standing(hasCard = true)
      runCurrent()

      assertEquals(TextChoice.Own, model.options().text)
    }

  @Test
  fun aRefund_withOwnTextPicked_dropsItAndTheCopyHasNone() =
    test {
      val model = model()
      model.setText(TextChoice.Own)
      model.setOwnTitle("summer '94")
      runCurrent()

      guest()
      runCurrent()
      model.start()
      runCurrent()

      assertEquals(TextChoice.Off, model.state.value.text)
      assertEquals(OnScreenText.Off, session.started.single().text)
    }

  @Test
  fun start_ownTextForAMember_asksForTheTitleAndTheDate() =
    test {
      val model = model()
      model.setText(TextChoice.Own)
      model.setOwnTitle("summer '94")
      model.stepOwnClock(ClockField.Year, -1)
      runCurrent()

      model.start()
      runCurrent()

      val own = assertIs<OnScreenText.Own>(session.started.single().text).text
      assertEquals("SUMMER '94", own.title)
      val start = repository.current.single().ownTextStart()
      assertEquals(start.year - 1, own.at?.year)
    }

  @Test
  fun start_ownTextWithNothingToDraw_asksForNone() =
    test {
      val model = model()
      model.setText(TextChoice.Own)
      model.setOwnShowsDate(false)
      runCurrent()

      model.start()
      runCurrent()

      assertEquals(OnScreenText.Off, session.started.single().text)
    }

  @Test
  fun ownText_isRememberedForTheNextCopy() =
    test {
      val first = model()
      first.setText(TextChoice.Own)
      first.setOwnTitle("beach")
      first.setOwnShowsDate(false)
      advanceTimeBy(1.seconds)
      runCurrent()

      assertEquals(
        "BEACH",
        settings.settings.value.ownText
          ?.title,
      )
      val next = model().options().ownText
      assertEquals("BEACH", next.title)
      assertFalse(next.showsDate)
    }

  @Test
  fun ownText_neverSet_startsAtTheFirstVideosDate() =
    test {
      val options = model().options()

      assertEquals(repository.current.single().ownTextStart(), options.ownText.at)
    }

  @Test
  fun ownText_edits_renderItsPreviewOnceTheyStopAndLeaveTheEstimate() =
    test {
      previewer.draws = true
      val model = model()
      model.setText(TextChoice.Own)
      runCurrent()
      val rendered = previewer.requests.size
      val estimates = exporter.estimates.size

      model.setOwnTitle("s")
      model.setOwnTitle("su")
      model.setOwnTitle("sum")
      runCurrent()
      assertEquals(rendered, previewer.requests.size)
      advanceTimeBy(1.seconds)
      runCurrent()

      val again = previewer.requests.drop(rendered)
      assertEquals(1, again.size)
      assertEquals("SUM", assertIs<OnScreenText.Own>(again.single().text).text.title)
      assertEquals(estimates, exporter.estimates.size)
    }

  @Test
  fun ownCapacity_followsTheShape() =
    test {
      val model = model()

      model.setShape(PictureShape.Square)
      runCurrent()

      assertEquals(21, model.options().ownCapacity)
    }

  @Test
  fun ownClock_decadeBack_savesOnceTheEditsStopAndRendersOnce() =
    test {
      previewer.draws = true
      val model = model()
      model.setText(TextChoice.Own)
      model.stepOwnClock(ClockField.Year, 30)
      advanceTimeBy(1.seconds)
      runCurrent()
      val rendered = previewer.requests.size
      val year =
        model
          .options()
          .ownText.at!!
          .year

      model.stepOwnClock(ClockField.Year, -10)
      runCurrent()
      assertEquals(rendered, previewer.requests.size)
      advanceTimeBy(1.seconds)
      runCurrent()

      val again = previewer.requests.drop(rendered)
      assertEquals(1, again.size)
      assertEquals(year - 10, assertIs<OnScreenText.Own>(again.single().text).text.at?.year)
      assertEquals(
        year - 10,
        settings.settings.value.ownText
          ?.at
          ?.year,
      )
    }

  @Test
  fun ownText_titleOnly_leavesTheClockUnsetForTheNextTape() =
    test {
      val model = model()
      model.setText(TextChoice.Own)
      model.setOwnTitle("beach")
      advanceTimeBy(1.seconds)
      runCurrent()

      val stored = assertNotNull(settings.settings.value.ownText)
      assertEquals("BEACH", stored.title)
      assertNull(stored.at)
    }

  @Test
  fun ownText_emptyTitle_isNoEdit() =
    test {
      val model = model()
      model.setText(TextChoice.Own)
      model.setOwnTitle("")
      advanceTimeBy(1.seconds)
      runCurrent()

      assertNull(settings.settings.value.ownText)
    }
}
