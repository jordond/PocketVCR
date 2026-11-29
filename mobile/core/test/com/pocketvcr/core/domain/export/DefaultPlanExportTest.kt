package com.pocketvcr.core.domain.export

import com.pocketvcr.core.data.settings.FakeSettingsRepository
import com.pocketvcr.core.data.tape.FakeTapeRepository
import com.pocketvcr.core.domain.tape.play.DefaultSettleFrame
import com.pocketvcr.core.domain.tape.play.DefaultTapeAvailability
import com.pocketvcr.core.model.export.ExportEstimate
import com.pocketvcr.core.model.export.ExportQuality
import com.pocketvcr.core.model.export.OnScreenText
import com.pocketvcr.core.model.look.VhsLook
import com.pocketvcr.core.model.tape.tape
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.media.FakeTapeExporter
import com.pocketvcr.core.platform.media.FakeVideoProber
import com.pocketvcr.core.platform.storage.FreeSpace
import com.pocketvcr.core.platform.video.FakeVideoAccess
import com.pocketvcr.core.platform.video.FakeVideoDownloads
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.minutes

private val First = VideoRef.File("first.mp4")
private val Second = VideoRef.File("second.mp4")

class DefaultPlanExportTest {
  private val repository = FakeTapeRepository()
  private val access = FakeVideoAccess()
  private val exporter = FakeTapeExporter()
  private val inputs = FakeExportInputs()
  private var free: Long? = null
  private val plan =
    DefaultPlanExport(
      DefaultSettleFrame(repository, FakeVideoProber(), FakeVideoDownloads()),
      DefaultTapeAvailability(access),
      FakeSettingsRepository(),
      inputs,
      exporter,
      FreeSpace { free },
    )
  private val made = tape(First, Second, length = 3.minutes)

  @Test
  fun settle_aVideoIsGone_saysWhichPart() =
    runTest {
      access.gone = setOf(Second)

      assertEquals(setOf(made.parts[1].id), plan.settle(made).missing)
    }

  @Test
  fun settle_nothingIsGone_missesNothing() =
    runTest {
      assertEquals(emptySet(), plan.settle(made).missing)
    }

  @Test
  fun qualities_frameIs720High_offersUpTo720() =
    runTest {
      exporter.frameHeight = 720

      assertEquals(listOf(ExportQuality.P480, ExportQuality.P720), plan.qualities(made, made.parts))
    }

  @Test
  fun qualities_frameHeightUnknown_offersEveryQuality() =
    runTest {
      exporter.frameHeight = null

      assertEquals(ExportQuality.entries, plan.qualities(made, made.parts))
    }

  @Test
  fun qualities_frameUnderTheLowest_offersTheLowest() =
    runTest {
      exporter.frameHeight = 100

      assertEquals(listOf(ExportQuality.entries.first()), plan.qualities(made, made.parts))
    }

  @Test
  fun qualities_noVideos_offersEveryQuality() =
    runTest {
      exporter.frameHeight = 720

      assertEquals(ExportQuality.entries, plan.qualities(made, emptyList()))
    }

  @Test
  fun estimate_laysThePartsThenSaysTheBytesAndTheSpace() =
    runTest {
      exporter.estimate = 500L
      free = 1_000L

      val estimates = plan.estimate(made, made.parts, VhsLook(), ExportQuality.P720, OnScreenText.Off).toList()

      assertEquals(
        listOf(ExportEstimate(made.parts), ExportEstimate(made.parts, bytes = 500L, freeBytes = 1_000L)),
        estimates,
      )
    }

  @Test
  fun request_holdsTheIncludedPartsAndTheChoices() =
    runTest {
      val look = VhsLook()

      val request =
        plan.request(
          made,
          made.parts.take(1),
          look,
          ExportQuality.P720,
          OnScreenText.PlayAndCounter,
          watermark = true,
        )

      assertEquals(made.parts.take(1), request?.parts)
      assertEquals(made.id, request?.tape)
      assertEquals(look, request?.look)
      assertEquals(ExportQuality.P720, request?.quality)
      assertEquals(OnScreenText.PlayAndCounter, request?.text)
      assertEquals(true, request?.watermark)
    }

  @Test
  fun request_noVideos_isNull() =
    runTest {
      assertNull(plan.request(made, emptyList(), VhsLook(), ExportQuality.P720, OnScreenText.Off, watermark = false))
    }
}
