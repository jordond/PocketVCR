package com.pocketvcr.core.domain.crash

import com.pocketvcr.core.model.tape.video.VideoRef
import kotlin.test.Test
import kotlin.test.assertEquals

internal class VideoSourceTest {
  @Test
  fun source_ofAContentUri_namesTheAppThatServedItAndNotTheVideo() {
    assertEquals("uri:media", VideoRef.Uri("content://media/external/video/media/42").source)
  }

  @Test
  fun source_ofAnotherUri_namesItsScheme() {
    assertEquals("uri:file", VideoRef.Uri("file:///private/var/mobile/clip.mov").source)
  }

  @Test
  fun source_ofAFile_namesNoPath() {
    assertEquals("file", VideoRef.File("/storage/emulated/0/holiday.mp4").source)
  }
}
