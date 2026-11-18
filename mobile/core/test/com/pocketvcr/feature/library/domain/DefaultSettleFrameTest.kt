package com.pocketvcr.feature.library.domain

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.domain.look.PictureRatio
import com.pocketvcr.core.domain.tape.DefaultTapeFrame
import com.pocketvcr.core.domain.tape.FakeTapeRepository
import com.pocketvcr.core.domain.tape.NewPart
import com.pocketvcr.core.domain.tape.VideoInfo
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.domain.tape.addVideo
import com.pocketvcr.core.platform.files.FakeVideoDownloads
import com.pocketvcr.core.platform.files.PendingVideo
import com.pocketvcr.core.platform.media.FakeVideoProber
import com.pocketvcr.core.platform.media.ProbeOutcome
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

private val Video = VideoRef.File("a.mp4")
private val Length = 1.minutes
private val Tall = IntSize(1080, 1920)

class DefaultSettleFrameTest {
  private val repository = FakeTapeRepository()
  private val prober = FakeVideoProber()
  private val downloads = FakeVideoDownloads()
  private val settle = DefaultSettleFrame(repository, prober, downloads)

  @Test
  fun invoke_aProvisionalFrameWhoseFirstVideoIsOnTheDevice_readsItAndStoresItsShape() =
    runTest {
      prober.outcomes[Video] = ProbeOutcome.Playable(VideoInfo(Length, Tall, frameRate = 30f))
      val tape = repository.add(NewPart(Video, Length, recordedAt = null))

      val settled = settle(tape)

      assertEquals(PictureRatio(1080, 1920), settled.frame)
      assertFalse(settled.frameProvisional)
      assertEquals(settled, repository.current.single())
    }

  @Test
  fun invoke_aProvisionalFrameWhoseFirstVideoIsNotOnTheDevice_takesWhatThePlatformSaysAndReadsNothing() =
    runTest {
      downloads.pending[Video] = PendingVideo(Length, Tall)
      val tape = repository.add(NewPart(Video, Length, recordedAt = null))

      val settled = settle(tape)

      assertEquals(PictureRatio(1080, 1920), settled.frame)
      assertTrue(prober.probed.isEmpty())
    }

  @Test
  fun invoke_aProvisionalFrameWhoseFirstVideoHasASizeAlready_isSettledFromItAndReadsNothing() =
    runTest {
      val tape = repository.add(NewPart(Video, Length, recordedAt = null, displaySize = Tall))

      val settled = settle(tape)

      assertEquals(PictureRatio(1080, 1920), settled.frame)
      assertTrue(prober.probed.isEmpty())
      assertTrue(downloads.asked.isEmpty())
    }

  @Test
  fun invoke_aProvisionalFrameWhoseFirstVideoCannotBeRead_staysProvisional() =
    runTest {
      val tape = repository.add(NewPart(Video, Length, recordedAt = null))

      val settled = settle(tape)

      assertEquals(DefaultTapeFrame, settled.frame)
      assertTrue(settled.frameProvisional)
    }

  @Test
  fun invoke_aFrameThatIsNotProvisional_isLeftAndNothingIsRead() =
    runTest {
      val tape = repository.addVideo(Video, Length, frame = PictureRatio(4, 3))

      assertEquals(tape, settle(tape))
      assertTrue(prober.probed.isEmpty())
    }
}
