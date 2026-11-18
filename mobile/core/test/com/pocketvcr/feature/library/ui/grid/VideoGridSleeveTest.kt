package com.pocketvcr.feature.library.ui.grid

import com.pocketvcr.core.platform.media.BlankImageBitmap
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/**
 * What the taping card's sleeve is printed from is the Model's, which lists the videos, so it does
 * not depend on the first video's cell being on the screen.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal class VideoGridSleeveTest : VideoGridTestBase() {
  private val shot = Instant.parse("2024-08-14T18:30:00Z")

  @Test
  fun confirm_severalPicked_printsTheSleeveFromTheFirstVideoPickedWithItsPicture() =
    test {
      fake.videos =
        fake.videos.mapIndexed { index, video ->
          if (index == 7) video.copy(duration = 4.minutes, recordedAt = shot) else video
        }
      val picture = BlankImageBitmap()
      thumbnails.image = picture
      val model = model()
      model.thumbnail(id(0), CellPx)
      model.startSelecting()
      pick(model, 7, 2)

      model.confirm()
      runCurrent()

      val sleeve = model.state.value.sleeve!!
      assertEquals(fake.videos[7], sleeve.first)
      assertEquals(shot, sleeve.first?.recordedAt)
      assertEquals(4.minutes, sleeve.first?.duration)
      assertSame(picture, sleeve.picture)
      assertEquals(id(7) to CellPx, thumbnails.requested.last())
    }

  @Test
  fun confirm_videosAddedToATape_printsTheTapesOwnLabelPictureAndNoVideos() =
    test {
      val tape = tapeOfVideos(0, 3)
      val picture = BlankImageBitmap()
      labels.picture = picture
      val model = model()
      model.addTo(tape.id)
      runCurrent()
      pick(model, 5, 6)

      model.confirm()
      runCurrent()

      val sleeve = model.state.value.sleeve!!
      assertNull(sleeve.first)
      assertSame(picture, sleeve.picture)
      assertEquals(listOf(tape.id), labels.made)
      assertEquals(emptyList(), thumbnails.requested)
    }

  @Test
  fun keepBrowsing_takesTheSleeveAwayWithTheCard() =
    test {
      val model = model()
      model.startSelecting()
      pick(model, 1, 2)
      model.confirm()
      runCurrent()

      model.keepBrowsing()
      runCurrent()

      assertNull(model.state.value.sleeve)
    }

  private companion object {
    const val CellPx = 240
  }
}
