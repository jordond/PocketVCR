package com.pocketvcr.feature.export.ui

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.data.analytics.NoAnalytics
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
import com.pocketvcr.core.model.export.ExportFrom
import com.pocketvcr.core.model.export.ExportQuality
import com.pocketvcr.core.model.export.ExportState
import com.pocketvcr.core.model.export.OnScreenText
import com.pocketvcr.core.model.look.PictureRatio
import com.pocketvcr.core.model.membership.Standing
import com.pocketvcr.core.model.tape.NewPart
import com.pocketvcr.core.model.tape.Tape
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
import com.pocketvcr.feature.export.ui.ExportStep
import com.pocketvcr.testing.ModelTest
import com.pocketvcr.testing.playable
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

private val First = VideoRef.File("first.mp4")
private val Second = VideoRef.File("second.mp4")
private val Third = VideoRef.File("third.mp4")

class ExportModelPartsTest : ModelTest() {
  private val gates = GateRequests()
  private val repository = FakeTapeRepository()
  private val exporter = FakeTapeExporter().also { it.frameHeight = 1080 }
  private val access = FakeVideoAccess()
  private val inputs = FakeExportInputs()
  private val prober = FakeVideoProber()
  private val settleFrame = DefaultSettleFrame(repository, prober, FakeVideoDownloads())
  private val session = FakeExportSession()
  private val previewer = FakeExportPreviewer()
  private val settings = FakeSettingsRepository()

  private suspend fun shelve(
    vararg videos: VideoRef,
    recordedAt: Instant? = null,
  ): Tape {
    val tape = repository.addVideo(videos.first(), 3.minutes, recordedAt)
    repository.addParts(tape.id, videos.drop(1).map { NewPart(it, 3.minutes, recordedAt = null) })
    repository.current
      .first { it.id == tape.id }
      .parts
      .forEach { repository.setReady(tape.id, it.id, true) }
    return repository.current.first { it.id == tape.id }
  }

  private fun TestScope.open(tape: Tape): ExportModel {
    val membership = FakeMembershipRepository(Standing(hasCard = true))
    return ExportModel(
      tape.id,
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
        FreeSpace { null },
        membership,
        FakeTapeCopies(),
        FakeVideoProber(),
      ),
      DefaultPreviewExport(
        inputs,
        previewer,
        FakeVideoThumbnailer(),
        DefaultTapeAvailability(access, FakeTapeCopies()),
      ),
      TapePlayerFactory { FakeTapePlayer() },
      DefaultReadDisplay(FakeRemoteConfigRepository(), FakeStoreDisplayRepository(), membership, Clock.System),
      FakeReviewPrompter(),
      NoAnalytics,
      gates,
      appScope,
    ).also {
      runCurrent()
    }
  }

  private fun ExportModel.options(): ExportStep.Options = assertIs<ExportStep.Options>(state.value.step)

  @Test
  fun open_aTapeWhoseFrameIsProvisional_previewsAndCopiesItInTheShapeOfItsFirstVideo() =
    test {
      prober.outcomes[First] = playable(3.minutes, IntSize(1080, 1920))
      val tape = repository.add(NewPart(First, 3.minutes, recordedAt = null))
      assertTrue(tape.frameProvisional)

      val model = open(tape)
      model.start()
      runCurrent()

      assertEquals(setOf(PictureRatio(1080, 1920)), previewer.requests.map { it.frame }.toSet())
      assertEquals(PictureRatio(1080, 1920), session.request?.frame)
    }

  @Test
  fun request_afterTheShelfIsEdited_holdsThePartsAsTheyWereWhenStarted() =
    test {
      val tape = shelve(First, Second, Third)
      val model = open(tape)
      val before = tape.parts
      model.start()
      runCurrent()

      repository.setTrim(tape.id, before[1].id, from = 10.seconds, to = 40.seconds)
      repository.removePart(tape.id, before[2].id)
      runCurrent()

      assertEquals(before, session.started.single().parts)
      assertEquals(
        2,
        model.state.value.tape!!
          .parts.size,
      )
    }

  @Test
  fun request_ofATapeOfSeveral_isMadeFromTheCopies() =
    test {
      val model = open(shelve(First, Second))

      model.start()
      runCurrent()

      assertEquals(ExportFrom.Copies, session.started.single().from)
    }

  @Test
  fun request_ofATapeOfOneWholeVideo_isMadeFromTheOriginal() =
    test {
      val model = open(shelve(First))

      model.start()
      runCurrent()

      assertEquals(ExportFrom.Originals, session.started.single().from)
    }

  @Test
  fun request_ofATapeOfOneTrimmedVideo_isMadeFromTheCopy() =
    test {
      val tape = shelve(First)
      repository.setTrim(tape.id, tape.parts.single().id, from = 5.seconds, to = 30.seconds)
      val model = open(tape)

      model.start()
      runCurrent()

      assertEquals(ExportFrom.Copies, session.started.single().from)
    }

  @Test
  fun request_carriesTheTapesFrame() =
    test {
      val tape = shelve(First, Second)
      val model = open(tape)

      model.start()
      runCurrent()

      assertEquals(tape.frame, session.started.single().frame)
    }

  @Test
  fun contents_ofATapeOfSeveral_countsEveryVideoAndTheTrimmedLength() =
    test {
      val tape = shelve(First, Second, Third)
      repository.setTrim(tape.id, tape.parts[0].id, from = null, to = 1.minutes)
      repository.setTrim(tape.id, tape.parts[1].id, from = 1.minutes, to = null)

      val contents = open(tape).options().contents

      assertEquals(ExportContents(videos = 3, of = 3, length = 1.minutes + 2.minutes + 3.minutes), contents)
      assertEquals(0, contents!!.gone)
    }

  @Test
  fun contents_whenAVideoIsGone_countsTheOnesLeftAndLeavesItOutOfTheLength() =
    test {
      val tape = shelve(First, Second, Third)
      access.gone = setOf(Second)

      val options = open(tape).options()

      assertEquals(ExportContents(videos = 2, of = 3, length = 6.minutes), options.contents)
      assertEquals(1, options.contents!!.gone)
      assertTrue(options.canStart)
    }

  @Test
  fun request_whenAVideoIsGone_leavesItOut() =
    test {
      val tape = shelve(First, Second, Third)
      access.gone = setOf(Second)
      val model = open(tape)

      model.start()
      runCurrent()

      assertEquals(
        listOf(First, Third),
        session.started
          .single()
          .parts
          .map { it.video },
      )
    }

  @Test
  fun contents_ofATapeOfOneWholeVideo_isNothingSoTheScreenLooksAsItDid() =
    test {
      assertNull(open(shelve(First)).options().contents)
    }

  @Test
  fun start_whenEveryVideoIsGone_isRefused() =
    test {
      val tape = shelve(First, Second)
      access.gone = setOf(First, Second)
      val model = open(tape)

      assertTrue(model.options().allGone)
      assertFalse(model.options().canStart)
      model.start()
      runCurrent()

      assertTrue(session.started.isEmpty())
    }

  @Test
  fun start_whenAVideoIsNotReady_stillStartsAndTheCopyMakesItsCopy() =
    test {
      val tape = shelve(First, Second)
      repository.setReady(tape.id, tape.parts[1].id, false)
      val model = open(tape)

      assertTrue(model.options().canStart)
      model.start()
      runCurrent()

      assertEquals(
        2,
        session.started
          .single()
          .parts.size,
      )
    }

  @Test
  fun start_whenAVideoWasDeletedWhileTheScreenWasOpen_leavesItOut() =
    test {
      val tape = shelve(First, Second, Third)
      val model = open(tape)
      access.gone = setOf(Third)

      model.start()
      runCurrent()

      assertEquals(
        listOf(First, Second),
        session.started
          .single()
          .parts
          .map { it.video },
      )
    }

  @Test
  fun retry_whenAVideoWasDeletedSince_leavesItOut() =
    test {
      val tape = shelve(First, Second, Third)
      val model = open(tape)
      access.gone = setOf(First)

      model.retry()
      runCurrent()

      assertEquals(
        listOf(Second, Third),
        session.started
          .single()
          .parts
          .map { it.video },
      )
    }

  @Test
  fun request_dateStampOnATapeOfSeveral_givesAnUndatedVideoTheDayTheTapeWasAdded() =
    test {
      val tape = shelve(First, Second, recordedAt = Instant.fromEpochSeconds(1_000_000))
      val model = open(tape)
      model.setText(TextChoice.DateStamp)

      model.start()
      runCurrent()

      assertEquals(OnScreenText.DateStamp(tape.addedAt), session.started.single().text)
    }

  @Test
  fun request_dateStampOnATapeOfOne_givesAnUndatedVideoTheDayTheTapeWasAdded() =
    test {
      val tape = shelve(First, recordedAt = Instant.fromEpochSeconds(1_000_000))
      val model = open(tape)
      model.setText(TextChoice.DateStamp)

      model.start()
      runCurrent()

      assertEquals(OnScreenText.DateStamp(tape.addedAt), session.started.single().text)
    }

  @Test
  fun request_dateStampOnATapeCutDownToAnUndatedVideo_isNotTheRemovedVideosDate() =
    test {
      val made = shelve(First, Second, recordedAt = Instant.fromEpochSeconds(1_000_000))
      repository.removePart(made.id, made.parts.first().id)
      val tape = repository.current.first { it.id == made.id }
      assertNull(tape.parts.single().recordedAt)
      assertNotEquals(tape.addedAt, tape.shotAt)
      val model = open(tape)
      model.setText(TextChoice.DateStamp)

      model.start()
      runCurrent()

      assertEquals(OnScreenText.DateStamp(tape.addedAt), session.started.single().text)
    }

  @Test
  fun estimate_whenAVideoBecomesReady_isNotMadeAgain() =
    test {
      val tape = shelve(First, Second)
      repository.setReady(tape.id, tape.parts[1].id, false)
      open(tape)
      val estimates = exporter.estimates.size
      val previews = previewer.requests.size

      repository.setReady(tape.id, tape.parts[1].id, true)
      runCurrent()

      assertEquals(estimates, exporter.estimates.size)
      assertEquals(previews, previewer.requests.size)
    }

  @Test
  fun estimateAndPreviewAndQualities_areAskedForTheSourceOfTheRequest() =
    test {
      previewer.draws = true
      val tape = shelve(First, Second)
      access.gone = setOf(Second)
      val model = open(tape)

      model.start()
      runCurrent()

      assertEquals(ExportFrom.Copies, exporter.estimates.last().from)
      assertEquals(ExportFrom.Copies, previewer.requests.first().from)
      assertEquals(ExportFrom.Copies, session.started.single().from)
    }

  @Test
  fun retry_whenEveryVideoIsGoneNow_closesTheFailureAndShowsTheLine() =
    test {
      val tape = shelve(First, Second)
      val model = open(tape)
      session.current.value = ExportState.Failed(tape.id, com.pocketvcr.core.model.media.MediaError.NoSpace)
      runCurrent()
      access.gone = setOf(First, Second)

      model.retry()
      runCurrent()

      assertEquals(1, session.discards)
      assertTrue(model.options().allGone)
      assertTrue(session.started.isEmpty())
    }

  @Test
  fun estimate_isOfTheTrimmedTape() =
    test {
      val tape = shelve(First, Second)
      repository.setTrim(tape.id, tape.parts[0].id, from = 20.seconds, to = 80.seconds)

      open(tape)

      val asked = exporter.estimates.last()
      assertEquals(listOf(60.seconds, 3.minutes), asked.parts.map { it.part.length })
      assertEquals(tape.frame, asked.frame)
    }

  @Test
  fun estimate_isLaidFromTheCopiesForATapeOfSeveral() =
    test {
      open(shelve(First, Second))

      assertEquals(ExportFrom.Copies, inputs.found.last().from)
    }

  @Test
  fun offered_followTheHeightOfTheTapesFrame() =
    test {
      exporter.frameHeight = 720

      val options = open(shelve(First, Second)).options()

      assertEquals(listOf(ExportQuality.P480, ExportQuality.P720), options.offered)
    }

  @Test
  fun offered_whenTheFramesHeightIsNotKnown_areAllUpTo1080() =
    test {
      exporter.frameHeight = null

      assertEquals(ExportQuality.UpTo1080, open(shelve(First, Second)).options().offered)
    }

  @Test
  fun preview_isInTheFirstVideoThatIsInTheCopy() =
    test {
      previewer.draws = true
      val tape = shelve(First, Second, Third)
      repository.setTrim(tape.id, tape.parts[1].id, from = 10.seconds, to = 70.seconds)
      access.gone = setOf(First)

      open(tape)

      val request = previewer.requests.first()
      assertEquals(listOf(Second, Third), request.parts.map { it.part.video })
      assertEquals(6.seconds, request.at)
    }

  @Test
  fun progress_whileTheCopyWaitsForVideos_saysSo() =
    test {
      val tape = shelve(First, Second)
      val model = open(tape)
      session.current.value = ExportState.Running(tape.id, fraction = 0f, remaining = null, waiting = true)
      runCurrent()

      assertTrue(assertIs<ExportStep.Progress>(model.state.value.step).waiting)

      session.current.value = ExportState.Running(tape.id, fraction = 0.1f, remaining = null)
      runCurrent()

      assertFalse(assertIs<ExportStep.Progress>(model.state.value.step).waiting)
    }

  @Test
  fun contents_whenATrimmedVideoIsShorterNow_isTheLengthThatWillBeCopied() =
    test {
      val tape = shelve(First, Second, Third)
      repository.setTrim(tape.id, tape.parts[0].id, from = null, to = 1.minutes)
      val whole = open(tape).options().contents!!.length
      inputs.measured[tape.parts[0].id] = 30.seconds

      val fitted = open(tape).options().contents!!.length

      assertEquals(whole - 30.seconds, fitted)
    }
}
