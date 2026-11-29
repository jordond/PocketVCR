package com.pocketvcr.core.data.library

import com.pocketvcr.core.model.library.DeviceVideoId
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.media.BlankImageBitmap
import com.pocketvcr.core.platform.media.pictures.FakeDeviceThumbnails
import com.pocketvcr.core.platform.video.DownloadProgress
import com.pocketvcr.core.platform.video.FakeVideoDownloads
import com.pocketvcr.core.platform.video.PendingVideo
import com.pocketvcr.core.platform.video.VideoDownloads
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

class LibraryVideosTest {
  private val video = VideoRef.Uri("content://media/1")

  @Test
  fun thumbnail_isTheDevicesAtTheSizeAskedFor() =
    runTest {
      val image = BlankImageBitmap()
      val thumbnails = FakeDeviceThumbnails(image)

      val read = LibraryVideos(thumbnails, FakeVideoDownloads()).thumbnail(DeviceVideoId("1"), 600)

      assertSame(image, read)
      assertEquals(listOf(DeviceVideoId("1") to 600), thumbnails.requested)
    }

  @Test
  fun inCloud_aPendingVideo_isTrue() =
    runTest {
      val downloads = FakeVideoDownloads().apply { pending[video] = PendingVideo(1.minutes) }

      assertTrue(LibraryVideos(FakeDeviceThumbnails(), downloads).inCloud(video))
    }

  @Test
  fun inCloud_aReadThatFails_countsAsOnTheDevice() =
    runTest {
      val failing =
        object : VideoDownloads {
          override suspend fun pending(video: VideoRef): PendingVideo? = throw IllegalStateException("no answer")

          override fun download(video: VideoRef): Flow<DownloadProgress> = emptyFlow()
        }

      assertFalse(LibraryVideos(FakeDeviceThumbnails(), failing).inCloud(video))
    }
}
