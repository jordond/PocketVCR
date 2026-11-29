package com.pocketvcr.core.platform.video

import com.pocketvcr.core.model.tape.video.VideoRef
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.runBlocking
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

class VideoAccessJvmTest {
  private val access = platformVideoAccess(Dispatchers.IO)

  @Test
  fun missing_fileThatExists_isNotMissing() {
    val file = File.createTempFile("video", ".mp4").apply { deleteOnExit() }
    val video = VideoRef.File(file.path)
    assertEquals(emptySet(), runBlocking { access.missing(listOf(video)) })
  }

  @Test
  fun missing_fileThatIsGone_isMissing() {
    val file = File.createTempFile("video", ".mp4").apply { delete() }
    val video = VideoRef.File(file.path)
    assertEquals(setOf<VideoRef>(video), runBlocking { access.missing(listOf(video)) })
  }

  @Test
  fun missing_uri_isNotMissing() {
    val video = VideoRef.Uri("content://media/external/video/1")
    assertEquals(emptySet(), runBlocking { access.missing(listOf(video)) })
  }
}
