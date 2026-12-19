package com.pocketvcr.feature.export.ui

import androidx.compose.ui.graphics.Color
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
import com.pocketvcr.core.model.export.ExportState
import com.pocketvcr.core.model.export.TapeLeader
import com.pocketvcr.core.model.look.PictureShape
import com.pocketvcr.core.model.look.TapeFormat
import com.pocketvcr.core.model.look.VhsLook
import com.pocketvcr.core.model.membership.Standing
import com.pocketvcr.core.model.settings.AppSettings
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.media.FakeExportPreviewer
import com.pocketvcr.core.platform.media.FakeTapeExporter
import com.pocketvcr.core.platform.media.FakeTapePlayer
import com.pocketvcr.core.platform.media.FakeVideoProber
import com.pocketvcr.core.platform.media.FakeVideoThumbnailer
import com.pocketvcr.core.platform.media.TapePlayerFactory
import com.pocketvcr.core.platform.media.copies.FakeTapeCopies
import com.pocketvcr.core.platform.share.StoryLimit
import com.pocketvcr.core.platform.storage.FreeSpace
import com.pocketvcr.core.platform.video.FakeVideoAccess
import com.pocketvcr.core.platform.video.FakeVideoDownloads
import com.pocketvcr.testing.ModelTest
import com.pocketvcr.ui.hardware.HardwareColors
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

private val Video = VideoRef.File("holiday.mp4")

class ExportModelLeaderTest : ModelTest() {
  private val repository = FakeTapeRepository()
  private val exporter = FakeTapeExporter().also { it.frameHeight = 1080 }
  private val access = FakeVideoAccess()
  private val inputs = FakeExportInputs()
  private val session = FakeExportSession()
  private val settings = FakeSettingsRepository()
  private val membership = FakeMembershipRepository(Standing(hasCard = true))

  private fun build(tape: TapeId): ExportModel =
    ExportModel(
      tape,
      repository,
      settings,
      session,
      membership,
      DefaultPlanExport(
        DefaultSettleFrame(repository, FakeVideoProber(), FakeVideoDownloads()),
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
        FakeExportPreviewer(),
        FakeVideoThumbnailer(),
        DefaultTapeAvailability(access, FakeTapeCopies()),
      ),
      TapePlayerFactory { FakeTapePlayer() },
      DefaultReadDisplay(FakeRemoteConfigRepository(), FakeStoreDisplayRepository(), membership, Clock.System),
      FakeReviewPrompter(),
      FakeAnalytics(),
      GateRequests(),
      appScope,
    )

  private suspend fun TestScope.model(
    length: Duration = 3.minutes,
    format: TapeFormat? = null,
  ): ExportModel {
    val id = repository.addVideo(Video, length).id
    if (format != null) repository.setLook(id, VhsLook(format = format))
    return build(id).also { runCurrent() }
  }

  private fun ExportModel.options(): ExportStep.Options = assertIs<ExportStep.Options>(state.value.step)

  private fun TestScope.startAndFinish(model: ExportModel): ExportStep.Done {
    model.start()
    runCurrent()
    session.current.value =
      ExportState.Finished(
        model.state.value.tape!!
          .id,
        VideoRef.File("out.mp4"),
        "holiday",
      )
    runCurrent()
    return assertIs<ExportStep.Done>(model.state.value.step)
  }

  @Test
  fun leader_byDefault_isOffAndNotSent() =
    test {
      val model = model()

      assertEquals(false, model.options().leader)
      assertTrue(exporter.estimates.isNotEmpty())
      assertTrue(exporter.estimates.none { it.leader })
      model.start()
      runCurrent()
      assertFalse(session.started.single().leader)
    }

  @Test
  fun leader_turnedOnBefore_isOnFromTheFirstEstimateAndSent() =
    test {
      settings.unread = AppSettings(tapeLeader = true)

      val model = model()

      assertEquals(true, model.options().leader)
      assertTrue(exporter.estimates.isNotEmpty())
      assertTrue(exporter.estimates.all { it.leader })
      model.start()
      runCurrent()
      assertTrue(session.started.single().leader)
    }

  @Test
  fun setLeader_off_isStoredEstimatedAndSent() =
    test {
      settings.update { it.copy(tapeLeader = true) }
      val model = model()

      model.setLeader(false)
      runCurrent()

      assertFalse(settings.settings.value.tapeLeader)
      assertEquals(false, model.options().leader)
      assertFalse(exporter.estimates.last().leader)
      model.start()
      runCurrent()
      assertFalse(session.started.single().leader)
    }

  @Test
  fun leader_onEveryFormat_isShownAndSent() =
    test {
      settings.update { it.copy(tapeLeader = true) }
      TapeFormat.entries.forEach { format ->
        val model = model(length = 10.seconds, format = format)

        assertEquals(true, model.options().leader, "$format")
        assertEquals(10.seconds + TapeLeader.Length, model.options().length, "$format")
        assertTrue(exporter.estimates.last().leader, "$format")
        model.setLeader(false)
        runCurrent()
        assertEquals(false, model.options().leader, "$format")
        assertFalse(exporter.estimates.last().leader, "$format")
        settings.update { it.copy(tapeLeader = true) }
      }
    }

  @Test
  fun length_withTheLeader_countsItsSecondsAndTheStoryLimit() =
    test {
      settings.update { it.copy(tapeLeader = true) }
      val model = model(length = 19.seconds)

      assertEquals(19.seconds + TapeLeader.Length, model.options().length)
      val done = startAndFinish(model)
      assertEquals(19.seconds + TapeLeader.Length, done.length)
      assertEquals(StoryLimit.TooLong, done.storyLimit)
    }

  @Test
  fun length_withoutTheLeader_isTheVideos() =
    test {
      val model = model(length = 19.seconds)
      model.setLeader(false)
      runCurrent()

      assertEquals(19.seconds, model.options().length)
      val done = startAndFinish(model)
      assertEquals(19.seconds, done.length)
      assertNull(done.storyLimit)
    }

  @Test
  fun setLeader_whileAShapeIsRead_readsTheShapeAgainWithIt() =
    test {
      val model = model()

      model.setShape(PictureShape.Square)
      model.setLeader(false)
      runCurrent()

      assertEquals(PictureShape.Square, model.options().shape)
      assertFalse(exporter.estimates.last().leader)
      assertEquals(
        PictureShape.Square,
        exporter.estimates
          .last()
          .look.shape,
      )
    }

  @Test
  fun qualities_forA4KVideo_askTheEncoderWithTheLeader() =
    test {
      exporter.holds4K()
      settings.update { it.copy(tapeLeader = true) }

      model(length = 10.seconds)

      assertEquals(listOf(true), exporter.leadersAsked.distinct())
    }

  @Test
  fun leader_isTheDecksBlue() {
    assertEquals(HardwareColors.blueScreen, Color(TapeLeader.Blue))
  }

  @Test
  fun aRunningCopy_onReopen_showsTheLeaderItWasAskedWith() =
    test {
      val first = model()
      first.setLeader(false)
      runCurrent()
      first.start()
      runCurrent()
      settings.update { it.copy(tapeLeader = true) }

      val reopened =
        build(
          first.state.value.tape!!
            .id,
        ).also { runCurrent() }

      assertFalse(reopened.state.value.leader)
    }
}
