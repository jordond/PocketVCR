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
import com.pocketvcr.core.model.look.VhsLook
import com.pocketvcr.core.model.membership.Standing
import com.pocketvcr.core.model.tape.TapeId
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
import com.pocketvcr.testing.ModelTest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes

private val Video = VideoRef.File("holiday.mp4")

class ExportModelHissTest : ModelTest() {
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

  private suspend fun TestScope.model(look: VhsLook = VhsLook()): Pair<TapeId, ExportModel> {
    val id = repository.addVideo(Video, 3.minutes).id
    repository.setLook(id, look)
    return id to build(id).also { runCurrent() }
  }

  private fun ExportModel.options(): ExportStep.Options = assertIs<ExportStep.Options>(state.value.step)

  @Test
  fun hiss_byDefault_startsAsTheTapeHasIt() =
    test {
      val (_, on) = model()
      val (_, off) = model(VhsLook(tapeHiss = false))

      assertTrue(on.options().hiss)
      assertFalse(off.options().hiss)
    }

  @Test
  fun setHiss_off_reachesTheCopyAndLeavesTheTapeAndTheSettings() =
    test {
      val (id, model) = model()
      val stored = settings.settings.value

      model.setHiss(false)
      runCurrent()
      model.start()
      runCurrent()

      assertFalse(
        session.started
          .single()
          .look.tapeHiss,
      )
      assertEquals(
        true,
        repository
          .tape(id)
          .first()
          ?.look
          ?.tapeHiss,
      )
      assertEquals(stored, settings.settings.value)
    }

  @Test
  fun setHiss_on_overATapeWithItOff_reachesTheCopy() =
    test {
      val (id, model) = model(VhsLook(tapeHiss = false))

      model.setHiss(true)
      runCurrent()

      assertTrue(model.options().hiss)
      model.start()
      runCurrent()
      assertTrue(
        session.started
          .single()
          .look.tapeHiss,
      )
      assertEquals(
        false,
        repository
          .tape(id)
          .first()
          ?.look
          ?.tapeHiss,
      )
    }

  @Test
  fun setHiss_outsideTheOptions_isIgnored() =
    test {
      val (_, model) = model()
      model.start()
      runCurrent()

      model.setHiss(false)

      assertEquals(null, model.state.value.hiss)
    }

  @Test
  fun aRunningCopy_onReopen_showsTheHissItWasAskedWith() =
    test {
      val (id, first) = model()
      first.setHiss(false)
      first.start()
      runCurrent()

      val reopened = build(id).also { runCurrent() }

      assertEquals(false, reopened.state.value.hiss)
    }
}
