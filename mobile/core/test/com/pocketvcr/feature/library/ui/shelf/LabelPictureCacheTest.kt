package com.pocketvcr.feature.library.ui.shelf

import com.pocketvcr.core.domain.tape.sleeve.FakeTapeLabels
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.tape
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.media.BlankImageBitmap
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.minutes

class LabelPictureCacheTest {
  private val labels = FakeTapeLabels()
  private val ready = tape(VideoRef.File("a.mp4"), length = 1.minutes)
  private val unready = ready.withFirstReady(false)

  private fun Tape.withFirstReady(ready: Boolean) = copy(parts = parts.map { it.copy(ready = ready) })

  @Test
  fun show_aPictureThatCouldNotBeMadeBeforeTheVideoWasReady_isTriedAgainOnceItIs() =
    runTest {
      val cache = LabelPictureCache(backgroundScope, labels)
      cache.show(listOf(unready))
      runCurrent()
      cache.show(listOf(unready))
      runCurrent()
      assertEquals(listOf(ready.id), labels.made)

      labels.picture = BlankImageBitmap()
      cache.show(listOf(ready))
      runCurrent()

      assertEquals(setOf(ready.id), cache.pictures.value.keys)
    }

  @Test
  fun show_aPictureThatCouldNotBeMadeOfAReadyVideo_isNotTriedAgain() =
    runTest {
      val cache = LabelPictureCache(backgroundScope, labels)
      repeat(2) {
        cache.show(listOf(ready))
        runCurrent()
      }

      assertEquals(listOf(ready.id), labels.made)
    }
}
