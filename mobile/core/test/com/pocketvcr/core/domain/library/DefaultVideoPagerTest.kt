package com.pocketvcr.core.domain.library

import com.pocketvcr.core.model.library.DeviceVideo
import com.pocketvcr.core.model.library.DeviceVideoId
import com.pocketvcr.core.model.library.LibraryAccess
import com.pocketvcr.core.model.library.PagePhase
import com.pocketvcr.core.model.library.VideoPage
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.library.FakeVideoLibrary
import com.pocketvcr.core.platform.library.VideoLibrary
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.minutes

private class HeldLibrary(
  private val base: FakeVideoLibrary,
) : VideoLibrary by base {
  var hold: CompletableDeferred<Unit>? = null

  override suspend fun page(
    offset: Int,
    size: Int,
  ): VideoPage {
    val page = base.page(offset, size)
    hold?.await()
    return page
  }
}

class DefaultVideoPagerTest {
  private val fake = FakeVideoLibrary(List(DefaultVideoPager.PageSize + 5) { video(it) })
  private val library = HeldLibrary(fake)
  private val pager = DefaultVideoPager(library)

  private fun video(index: Int) =
    DeviceVideo(DeviceVideoId("v$index"), VideoRef.Uri("content://videos/$index"), 1.minutes, recordedAt = null)

  private fun TestScope.begin() {
    pager.start(backgroundScope)
    runCurrent()
  }

  @Test
  fun start_loadsTheFirstPageAndNearEndAppendsTheNext() =
    runTest {
      begin()
      assertEquals(PagePhase.Loaded, pager.paged.value.phase)
      assertEquals(DefaultVideoPager.PageSize, pager.paged.value.videos.size)

      pager.nearEnd()
      runCurrent()

      assertEquals(DefaultVideoPager.PageSize + 5, pager.paged.value.videos.size)
    }

  @Test
  fun nearEnd_theListChangedSinceTheRequest_dropsThePage() =
    runTest {
      begin()
      library.hold = CompletableDeferred()
      pager.nearEnd()
      runCurrent()

      fake.videos = fake.videos.take(10)
      library.hold = null
      pager.leave()
      pager.resume()
      runCurrent()

      assertEquals(10, pager.paged.value.videos.size)
    }

  @Test
  fun resume_accessRevoked_showsNoVideos() =
    runTest {
      begin()
      pager.leave()

      fake.access = LibraryAccess.PickerOnly
      pager.resume()
      runCurrent()

      assertEquals(LibraryAccess.PickerOnly, pager.paged.value.access)
      assertEquals(emptyList(), pager.paged.value.videos)
      assertEquals(PagePhase.Loaded, pager.paged.value.phase)
    }

  @Test
  fun retryAndNearEnd_beforeStart_doNothing() =
    runTest {
      pager.retry()
      pager.nearEnd()
      runCurrent()

      assertEquals(PagePhase.Loading, pager.paged.value.phase)
      assertEquals(emptyList(), fake.requests)
    }

  @Test
  fun start_twice_loadsOnce() =
    runTest {
      begin()
      begin()

      assertEquals(1, fake.requests.size)
    }
}
