package com.pocketvcr.feature.export.ui

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.domain.config.FakeRemoteConfigRepository
import com.pocketvcr.core.domain.config.FakeStoreDisplayRepository
import com.pocketvcr.core.domain.export.ExportQuality
import com.pocketvcr.core.domain.export.ExportState
import com.pocketvcr.core.domain.export.FakeExportSession
import com.pocketvcr.core.domain.export.FakeExportSources
import com.pocketvcr.core.domain.export.OnScreenText
import com.pocketvcr.core.domain.export.PartSource
import com.pocketvcr.core.domain.look.PictureRatio
import com.pocketvcr.core.domain.membership.FakeMembershipRepository
import com.pocketvcr.core.domain.membership.Standing
import com.pocketvcr.core.domain.review.FakeReviewPrompter
import com.pocketvcr.core.domain.settings.FakeSettingsRepository
import com.pocketvcr.core.domain.tape.FakeTapeRepository
import com.pocketvcr.core.domain.tape.NewPart
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.VideoInfo
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.domain.tape.addVideo
import com.pocketvcr.core.platform.files.FakeVideoAccess
import com.pocketvcr.core.platform.files.FakeVideoDownloads
import com.pocketvcr.core.platform.files.FreeSpace
import com.pocketvcr.core.platform.media.FakeExportPreviewer
import com.pocketvcr.core.platform.media.FakeTapeExporter
import com.pocketvcr.core.platform.media.FakeVideoProber
import com.pocketvcr.core.platform.media.FakeVideoThumbnailer
import com.pocketvcr.core.platform.media.ProbeOutcome
import com.pocketvcr.feature.config.domain.DefaultReadDisplay
import com.pocketvcr.feature.export.domain.DefaultPlanExport
import com.pocketvcr.feature.export.domain.DefaultPreviewExport
import com.pocketvcr.feature.export.ui.ExportModel.Step
import com.pocketvcr.feature.library.domain.DefaultSettleFrame
import com.pocketvcr.feature.library.domain.DefaultTapeAvailability
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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

/** Copying a tape of several videos, or a trimmed one: what it holds, what it is made from, and what is refused. */
@OptIn(ExperimentalCoroutinesApi::class)
class ExportModelPartsTest {
  private val dispatcher = StandardTestDispatcher()
  private val repository = FakeTapeRepository()
  private val exporter = FakeTapeExporter().also { it.frameHeight = 1080 }
  private val access = FakeVideoAccess()
  private val sources = FakeExportSources()
  private val prober = FakeVideoProber()
  private val settleFrame = DefaultSettleFrame(repository, prober, FakeVideoDownloads())
  private val session = FakeExportSession()
  private val previewer = FakeExportPreviewer()
  private val settings = FakeSettingsRepository()

  @BeforeTest
  fun setUp() = Dispatchers.setMain(dispatcher)

  @AfterTest
  fun tearDown() = Dispatchers.resetMain()

  private fun test(body: suspend TestScope.() -> Unit) = runTest(dispatcher) { body() }

  /** A tape of [videos], each three minutes and ready. */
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
      repository,
      settings,
      session,
      membership,
      DefaultPlanExport(settleFrame, DefaultTapeAvailability(access), settings, sources, exporter, FreeSpace { null }),
      DefaultPreviewExport(sources, previewer, FakeVideoThumbnailer()),
      DefaultReadDisplay(FakeRemoteConfigRepository(), FakeStoreDisplayRepository(), membership, Clock.System),
      FakeReviewPrompter(),
    ).also {
      it.open(tape.id)
      runCurrent()
    }
  }

  private fun ExportModel.options(): Step.Options = assertIs<Step.Options>(state.value.step)

  @Test
  fun open_aTapeWhoseFrameIsProvisional_previewsAndCopiesItInTheShapeOfItsFirstVideo() =
    test {
      prober.outcomes[First] = ProbeOutcome.Playable(VideoInfo(3.minutes, IntSize(1080, 1920), frameRate = 30f))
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

      assertEquals(PartSource.Copies, session.started.single().source)
    }

  @Test
  fun request_ofATapeOfOneWholeVideo_isMadeFromTheOriginal() =
    test {
      val model = open(shelve(First))

      model.start()
      runCurrent()

      assertEquals(PartSource.Originals, session.started.single().source)
    }

  @Test
  fun request_ofATapeOfOneTrimmedVideo_isMadeFromTheCopy() =
    test {
      val tape = shelve(First)
      repository.setTrim(tape.id, tape.parts.single().id, from = 5.seconds, to = 30.seconds)
      val model = open(tape)

      model.start()
      runCurrent()

      assertEquals(PartSource.Copies, session.started.single().source)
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

      assertEquals(Contents(videos = 3, of = 3, length = 1.minutes + 2.minutes + 3.minutes), contents)
      assertEquals(0, contents!!.gone)
    }

  @Test
  fun contents_whenAVideoIsGone_countsTheOnesLeftAndLeavesItOutOfTheLength() =
    test {
      val tape = shelve(First, Second, Third)
      access.gone = setOf(Second)

      val options = open(tape).options()

      assertEquals(Contents(videos = 2, of = 3, length = 6.minutes), options.contents)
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

      assertEquals(PartSource.Copies, exporter.estimates.last().source)
      assertEquals(PartSource.Copies, previewer.requests.first().source)
      assertEquals(PartSource.Copies, session.started.single().source)
    }

  @Test
  fun retry_whenEveryVideoIsGoneNow_closesTheFailureAndShowsTheLine() =
    test {
      val tape = shelve(First, Second)
      val model = open(tape)
      session.current.value = ExportState.Failed(tape.id, com.pocketvcr.core.domain.media.MediaError.NoSpace)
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

      assertEquals(PartSource.Copies, sources.found.last().source)
    }

  @Test
  fun offered_followTheHeightOfTheTapesFrame() =
    test {
      exporter.frameHeight = 720

      val options = open(shelve(First, Second)).options()

      assertEquals(listOf(ExportQuality.P480, ExportQuality.P720), options.offered)
    }

  @Test
  fun offered_whenTheFramesHeightIsNotKnown_areAllOfThem() =
    test {
      exporter.frameHeight = null

      assertEquals(ExportQuality.entries, open(shelve(First, Second)).options().offered)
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

      assertTrue(assertIs<Step.Progress>(model.state.value.step).waiting)

      session.current.value = ExportState.Running(tape.id, fraction = 0.1f, remaining = null)
      runCurrent()

      assertFalse(assertIs<Step.Progress>(model.state.value.step).waiting)
    }

  @Test
  fun contents_whenATrimmedVideoIsShorterNow_isTheLengthThatWillBeCopied() =
    test {
      val tape = shelve(First, Second, Third)
      repository.setTrim(tape.id, tape.parts[0].id, from = null, to = 1.minutes)
      val whole = open(tape).options().contents!!.length
      sources.measured[tape.parts[0].id] = 30.seconds

      val fitted = open(tape).options().contents!!.length

      assertEquals(whole - 30.seconds, fitted)
    }
}
