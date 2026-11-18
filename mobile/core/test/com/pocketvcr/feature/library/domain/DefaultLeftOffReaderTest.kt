package com.pocketvcr.feature.library.domain

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.domain.tape.VideoInfo
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.platform.files.FakeVideoDownloads
import com.pocketvcr.core.platform.media.BlankImageBitmap
import com.pocketvcr.core.platform.media.FakeRecordedDateReader
import com.pocketvcr.core.platform.media.FakeVideoProber
import com.pocketvcr.core.platform.media.FakeVideoThumbnailer
import com.pocketvcr.core.platform.media.ProbeOutcome
import com.pocketvcr.core.platform.media.Thumbnail
import com.pocketvcr.core.platform.media.ThumbnailOutcome
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

class DefaultLeftOffReaderTest {
  private val shot = Instant.fromEpochMilliseconds(1_600_000_000_000)
  private val prober = FakeVideoProber(ProbeOutcome.Playable(VideoInfo(2.minutes, IntSize(1920, 1080), 30f)))
  private val thumbnailer = FakeVideoThumbnailer()
  private var closed = 0
  private val reader =
    DefaultLeftOffReader(prober, FakeRecordedDateReader(date = shot), FakeVideoDownloads(), thumbnailer)

  private fun video(index: Int) = VideoRef.Uri("content://left/$index")

  private fun made() = ThumbnailOutcome.Made(Thumbnail(BlankImageBitmap()) { closed++ })

  @Test
  fun facts_areTheLengthAndTheDate() =
    runTest {
      val facts = reader.facts(video(1))

      assertEquals(2.minutes, facts.length)
      assertEquals(shot, facts.recordedAt)
    }

  @Test
  fun facts_askedAgain_areKeptAndNotRead() =
    runTest {
      reader.facts(video(1))
      reader.facts(video(1))

      assertEquals(1, prober.probed.size)
    }

  @Test
  fun picture_askedAgain_isKeptAndNotDecodedAgain() =
    runTest {
      thumbnailer.outcome = made()

      assertNotNull(reader.picture(video(1), 42))
      assertNotNull(reader.picture(video(1), 42))

      assertEquals(1, thumbnailer.requests.size)
    }

  @Test
  fun picture_thatCannotBeRead_isNull() =
    runTest {
      assertNull(reader.picture(video(1), 42))
    }

  @Test
  fun picture_manyOfThem_closeTheOnesUnusedLongest() =
    runTest {
      repeat(30) {
        thumbnailer.outcome = made()
        reader.picture(video(it), 42)
      }

      assertEquals(6, closed)
    }

  @Test
  fun release_closesWhatIsKept() =
    runTest {
      thumbnailer.outcome = made()
      reader.picture(video(1), 42)

      reader.release()

      assertEquals(1, closed)
    }
}
