package com.pocketvcr.core.domain.export

import com.pocketvcr.core.domain.tape.play.DefaultTapeAvailability
import com.pocketvcr.core.model.export.ExportPreview
import com.pocketvcr.core.model.export.OnScreenText
import com.pocketvcr.core.model.look.VhsLook
import com.pocketvcr.core.model.tape.tape
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.media.BlankImageBitmap
import com.pocketvcr.core.platform.media.FakeExportPreviewer
import com.pocketvcr.core.platform.media.FakeVideoThumbnailer
import com.pocketvcr.core.platform.media.ThumbnailOutcome
import com.pocketvcr.core.platform.media.VideoThumbnail
import com.pocketvcr.core.platform.media.copies.FakeTapeCopies
import com.pocketvcr.core.platform.video.FakeVideoAccess
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

private val Texts = listOf(OnScreenText.PlayAndCounter, OnScreenText.Off)

class DefaultPreviewExportTest {
  private val inputs = FakeExportInputs()
  private val previewer = FakeExportPreviewer()
  private val thumbnailer = FakeVideoThumbnailer()
  private val previews =
    DefaultPreviewExport(inputs, previewer, thumbnailer, DefaultTapeAvailability(FakeVideoAccess(), FakeTapeCopies()))
  private val made = tape(VideoRef.File("holiday.mp4"), length = 3.minutes)

  private fun TestScope.collect(
    texts: List<OnScreenText> = Texts,
    watermark: Boolean = false,
  ): Pair<List<ExportPreview>, Job> {
    val seen = mutableListOf<ExportPreview>()
    val job = launch { previews.previews(made, made.parts, VhsLook(), texts, watermark).collect { seen += it } }
    runCurrent()
    return seen to job
  }

  @Test
  fun previews_everyFrameRenders_givesOneForEachTextInOrder() =
    runTest {
      previewer.draws = true

      val (seen, job) = collect()

      assertEquals(Texts, seen.map { assertIs<ExportPreview.Framed>(it).text })
      assertEquals(listOf(true, true), previewer.requests.map { it.heightPx == PreviewHeightPx })
      job.cancel()
    }

  @Test
  fun previews_watermarked_rendersEachFrameWithTheWatermark() =
    runTest {
      previewer.draws = true

      val (_, job) = collect(watermark = true)

      assertTrue(previewer.requests.all { it.watermark })
      job.cancel()
    }

  @Test
  fun previews_noFrameRenders_givesTheVideosThumbnailOnce() =
    runTest {
      thumbnailer.outcome = ThumbnailOutcome.Made(VideoThumbnail(BlankImageBitmap()) {})

      val (seen, job) = collect()

      assertIs<ExportPreview.Plain>(seen.single())
      assertEquals(1, thumbnailer.requests.size)
      job.cancel()
    }

  @Test
  fun previews_thumbnailFails_isAskedAgainForTheNextFrame() =
    runTest {
      val (seen, job) = collect()

      assertTrue(seen.isEmpty())
      assertEquals(Texts.size, thumbnailer.requests.size)
      job.cancel()
    }

  @Test
  fun previews_givesThePicturesToTheCollector() =
    runTest {
      previewer.draws = true

      val (seen, job) = collect()
      assertTrue(job.isCompleted)
      assertEquals(0, previewer.closed)

      seen.forEach(ExportPreview::close)

      assertEquals(Texts.size, previewer.closed)
    }

  @Test
  fun previews_cancelledDuringARender_stopsItAndRendersNoMore() =
    runTest {
      previewer.draws = true
      previewer.renderTime = 1.seconds

      val (seen, job) = collect()
      job.cancel()
      advanceUntilIdle()

      assertTrue(seen.isEmpty())
      assertEquals(1, previewer.requests.size)
      assertEquals(1, previewer.cancelled)
    }

  @Test
  fun previews_cancelledAsAFrameIsDrawn_closesThePictureNobodyGot() =
    runTest {
      previewer.draws = true
      previewer.renderTime = 1.seconds
      previewer.finishesWhenCancelled = true

      val (seen, job) = collect()
      job.cancel()
      advanceUntilIdle()

      assertTrue(seen.isEmpty())
      assertEquals(1, previewer.closed)
    }

  @Test
  fun previews_firstTaken_leavesThePictureToTheCollector() =
    runTest {
      previewer.draws = true

      val first = previews.previews(made, made.parts, VhsLook(), Texts, false).first()

      assertEquals(0, previewer.closed)
      first.close()
      assertEquals(1, previewer.closed)
    }

  @Test
  fun previews_noVideos_givesNothing() =
    runTest {
      previewer.draws = true
      val seen = mutableListOf<ExportPreview>()

      val job = launch { previews.previews(made, emptyList(), VhsLook(), Texts, false).collect { seen += it } }
      runCurrent()

      assertTrue(seen.isEmpty())
      assertTrue(previewer.requests.isEmpty())
      job.cancel()
    }
}
