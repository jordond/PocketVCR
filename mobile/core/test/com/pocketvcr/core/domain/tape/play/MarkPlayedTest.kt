package com.pocketvcr.core.domain.tape.play

import com.pocketvcr.core.data.tape.FakeTapeRepository
import com.pocketvcr.core.data.tape.TapeRepository
import com.pocketvcr.core.data.tape.addVideo
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.video.VideoRef
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.time.Duration.Companion.minutes

class MarkPlayedTest {
  private val repository = FakeTapeRepository()

  @Test
  fun invoke_noTapePlayedBefore_isTheFirstAndMarksTheTape() =
    runTest {
      val tape = repository.addVideo(VideoRef.File("/a.mp4"), 1.minutes)
      val told = mutableListOf<Boolean>()

      MarkPlayed(repository)(tape.id) { told += it }

      assertEquals(listOf(true), told)
      assertNotNull(repository.current.single().lastPlayedAt)
    }

  @Test
  fun invoke_anotherTapePlayedBefore_isNotTheFirst() =
    runTest {
      val played = repository.addVideo(VideoRef.File("/a.mp4"), 1.minutes)
      val tape = repository.addVideo(VideoRef.File("/b.mp4"), 1.minutes)
      repository.markPlayed(played.id)
      val told = mutableListOf<Boolean>()

      MarkPlayed(repository)(tape.id) { told += it }

      assertEquals(listOf(false), told)
    }

  @Test
  fun invoke_aMarkThatFails_hasStillToldThePlay() =
    runTest {
      val tape = repository.addVideo(VideoRef.File("/a.mp4"), 1.minutes)
      val failing =
        object : TapeRepository by repository {
          override suspend fun markPlayed(id: TapeId) = throw IllegalStateException("disk full")
        }
      val told = mutableListOf<Boolean>()

      assertFailsWith<IllegalStateException> { MarkPlayed(failing)(tape.id) { told += it } }

      assertEquals(listOf(true), told)
    }
}
