package com.pocketvcr.core.domain.export

import com.pocketvcr.core.data.membership.FakeMembershipRepository
import com.pocketvcr.core.data.settings.FakeSettingsRepository
import com.pocketvcr.core.data.tape.FakeTapeRepository
import com.pocketvcr.core.domain.tape.play.DefaultSettleFrame
import com.pocketvcr.core.domain.tape.play.DefaultTapeAvailability
import com.pocketvcr.core.model.export.ExportEstimate
import com.pocketvcr.core.model.export.ExportFrom
import com.pocketvcr.core.model.export.ExportQuality
import com.pocketvcr.core.model.export.OnScreenText
import com.pocketvcr.core.model.look.VhsLook
import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.membership.Standing
import com.pocketvcr.core.model.tape.tape
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.media.FakeTapeExporter
import com.pocketvcr.core.platform.media.FakeVideoProber
import com.pocketvcr.core.platform.media.ProbeOutcome
import com.pocketvcr.core.platform.media.copies.FakeTapeCopies
import com.pocketvcr.core.platform.storage.FreeSpace
import com.pocketvcr.core.platform.video.FakeVideoAccess
import com.pocketvcr.core.platform.video.FakeVideoDownloads
import com.pocketvcr.testing.playable
import com.pocketvcr.testing.videoInfo
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

private val First = VideoRef.File("first.mp4")
private val Second = VideoRef.File("second.mp4")
private val UpTo1080 = listOf(ExportQuality.P480, ExportQuality.P720, ExportQuality.P1080)

class DefaultPlanExportTest {
  private val repository = FakeTapeRepository()
  private val access = FakeVideoAccess()
  private val copies = FakeTapeCopies()
  private val prober = FakeVideoProber(playable(3.minutes))
  private val exporter = FakeTapeExporter()
  private val inputs = FakeExportInputs()
  private var free: Long? = null
  private val membership = FakeMembershipRepository()
  private val plan = planWith(membership)

  private fun planWith(membership: FakeMembershipRepository) =
    DefaultPlanExport(
      DefaultSettleFrame(repository, FakeVideoProber(), FakeVideoDownloads()),
      DefaultTapeAvailability(access, copies),
      FakeSettingsRepository(),
      inputs,
      exporter,
      FreeSpace { free },
      membership,
      copies,
      prober,
    )

  private val made = tape(First, Second, length = 3.minutes)
  private val whole = tape(First, length = 3.minutes)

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

      assertEquals(listOf(ExportQuality.P480, ExportQuality.P720), plan.qualities(made, made.parts, leader = false))
    }

  @Test
  fun qualities_frameHeightUnknown_offersUpTo1080() =
    runTest {
      exporter.holds4K()
      exporter.frameHeight = null

      assertEquals(UpTo1080, plan.qualities(whole, whole.parts, leader = false))
    }

  @Test
  fun qualities_frameUnderTheLowest_offersTheLowest() =
    runTest {
      exporter.frameHeight = 100

      assertEquals(listOf(ExportQuality.entries.first()), plan.qualities(made, made.parts, leader = false))
    }

  @Test
  fun qualities_noVideos_offersUpTo1080() =
    runTest {
      exporter.holds4K()

      assertEquals(UpTo1080, plan.qualities(whole, emptyList(), leader = false))
    }

  @Test
  fun qualities_oneWholeLandscape4KVideo_offers4K() =
    runTest {
      exporter.holds4K()

      assertEquals(ExportQuality.entries, plan.qualities(whole, whole.parts, leader = false))
      assertEquals(listOf(ExportQuality.P2160), exporter.heightsAsked)
    }

  @Test
  fun qualities_oneWholePortrait4KVideo_offers4K() =
    runTest {
      // 2160 by 3840: 4K is its 2160 of the 3840 height, and an encoder may round that down to its alignment.
      exporter.frameHeight = 3840
      exporter.wholeVideoShortSide = 2160
      exporter.writtenHeight = 2160 - 16

      assertEquals(ExportQuality.entries, plan.qualities(whole, whole.parts, leader = false))
    }

  @Test
  fun qualities_aTapeOfTallVideosWithAFrameOver2160Tall_offers1080AtMost() =
    runTest {
      // Screen recordings at about 9:19.5 give a frame 2340 tall, laid from copies 1080 wide.
      exporter.frameHeight = 2340
      exporter.wholeVideoShortSide = null
      exporter.writtenHeight = 2160

      assertEquals(UpTo1080, plan.qualities(made, made.parts, leader = false))
      assertTrue(exporter.heightsAsked.isEmpty())
    }

  @Test
  fun qualities_oneWholePortrait1440pVideo_offers1080AtMost() =
    runTest {
      exporter.frameHeight = 2560
      exporter.wholeVideoShortSide = 1440
      exporter.writtenHeight = 2160

      assertEquals(UpTo1080, plan.qualities(whole, whole.parts, leader = false))
      assertTrue(exporter.heightsAsked.isEmpty())
    }

  @Test
  fun qualities_a4KVideoCutUnder2160Tall_offers1080AtMost() =
    runTest {
      // A portrait 4K video cut to 16:9 keeps 1215 of its height.
      exporter.holds4K()
      exporter.frameHeight = 1215

      assertEquals(UpTo1080, plan.qualities(whole, whole.parts, leader = false))
      assertTrue(exporter.heightsAsked.isEmpty())
    }

  @Test
  fun qualities_anEncoderThatWritesLessThan4K_offers1080AtMost() =
    runTest {
      exporter.holds4K()
      exporter.writtenHeight = 1080

      assertEquals(UpTo1080, plan.qualities(whole, whole.parts, leader = false))
    }

  @Test
  fun qualities_anEncoderThatCannotBeAsked_offers1080AtMost() =
    runTest {
      exporter.holds4K()
      exporter.writtenHeight = null

      assertEquals(UpTo1080, plan.qualities(whole, whole.parts, leader = false))
    }

  @Test
  fun qualities_forAGuestWhereTheStoreIsClosed_neverAsksTheEncoder() =
    runTest {
      exporter.holds4K()
      val closed = planWith(FakeMembershipRepository(storeOpen = false))

      assertEquals(UpTo1080, closed.qualities(whole, whole.parts, leader = false))
      assertTrue(exporter.heightsAsked.isEmpty())
    }

  @Test
  fun qualities_forAMemberWhereTheStoreIsClosed_offers4K() =
    runTest {
      exporter.holds4K()
      val closed = planWith(FakeMembershipRepository(Standing(hasCard = true), storeOpen = false))

      assertEquals(ExportQuality.entries, closed.qualities(whole, whole.parts, leader = false))
    }

  @Test
  fun estimate_laysThePartsThenSaysTheBytesAndTheSpace() =
    runTest {
      exporter.estimate = 500L
      free = 1_000L

      val estimates =
        plan
          .estimate(
            made,
            made.parts,
            VhsLook(),
            ExportQuality.P720,
            OnScreenText.Off,
            leader = true,
          ).toList()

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
          leader = true,
        )

      assertEquals(made.parts.take(1), request?.parts)
      assertEquals(made.id, request?.tape)
      assertEquals(look, request?.look)
      assertEquals(ExportQuality.P720, request?.quality)
      assertEquals(OnScreenText.PlayAndCounter, request?.text)
      assertEquals(true, request?.watermark)
      assertEquals(true, request?.leader)
    }

  @Test
  fun settle_aVideoThatIsGoneWithItsCopyHeld_missesNothing() =
    runTest {
      access.gone = setOf(Second)
      copies.store(Second, videoInfo(3.minutes))

      assertEquals(emptySet(), plan.settle(made).missing)
    }

  @Test
  fun settle_aVideoThatIsGoneWhoseHeldCopyDoesNotPlay_missesIt() =
    runTest {
      access.gone = setOf(Second)
      copies.store(Second, videoInfo(3.minutes))
      prober.outcomes[copies.copyOf(Second)] = ProbeOutcome.Unplayable(MediaError.Unreadable)

      assertEquals(setOf(made.parts[1].id), plan.settle(made).missing)
    }

  @Test
  fun request_aTapeOfOneWholeVideo_isFromTheOriginal() =
    runTest {
      val request =
        plan
          .request(
            whole,
            whole.parts,
            VhsLook(),
            ExportQuality.P720,
            OnScreenText.Off,
            watermark = false,
            leader = false,
          )

      assertEquals(ExportFrom.Originals, request?.from)
    }

  @Test
  fun request_aTapeOfOneWholeVideoThatIsGoneWithItsCopyHeld_isFromTheCopies() =
    runTest {
      access.gone = setOf(First)
      copies.store(First, videoInfo(3.minutes))

      val request =
        plan
          .request(
            whole,
            whole.parts,
            VhsLook(),
            ExportQuality.P720,
            OnScreenText.Off,
            watermark = false,
            leader = false,
          )

      assertEquals(ExportFrom.Copies, request?.from)
    }

  @Test
  fun qualities_aTapeOfOneWholeVideoThatIsGoneWithItsCopyHeld_laysItFromTheCopies() =
    runTest {
      access.gone = setOf(First)
      copies.store(First, videoInfo(3.minutes))

      plan.qualities(whole, whole.parts, leader = false)

      assertEquals(listOf(ExportFrom.Copies), inputs.found.map { it.from })
    }

  @Test
  fun request_noVideos_isNull() =
    runTest {
      assertNull(
        plan.request(
          made,
          emptyList(),
          VhsLook(),
          ExportQuality.P720,
          OnScreenText.Off,
          watermark = false,
          leader = false,
        ),
      )
    }
}
