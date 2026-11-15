package com.pocketvcr.core.platform.media.filmstrip

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.domain.look.PictureShape
import com.pocketvcr.core.domain.look.VhsLook
import com.pocketvcr.core.domain.tape.VideoInfo
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.platform.media.FakeVideoProber
import com.pocketvcr.core.platform.media.OnScreenText
import com.pocketvcr.core.platform.media.ProbeOutcome
import dev.jordond.filmstrip.effects.filters.camcorder.Camcorder
import dev.jordond.filmstrip.effects.overlay.ImageOverlay
import dev.jordond.filmstrip.geometry.Corner
import dev.jordond.filmstrip.media.ImageSource
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

private const val Tolerance = 0.0001f

/** The type is 6.4 percent of the short side and the picture is 7.4 type sizes wide. */
private const val PortraitScale = 0.064f * 7.4f

class WatermarksTest {
  private val video = VideoRef.File("holiday.mp4")
  private val bytes = byteArrayOf(1, 2, 3)
  private val prober = FakeVideoProber(playable(1920, 1080))

  private fun playable(
    width: Int,
    height: Int,
  ) = ProbeOutcome.Playable(VideoInfo(duration = 3.minutes, displaySize = IntSize(width, height), frameRate = 30f))

  private fun watermarks(picture: ByteArray? = bytes) = Watermarks({ picture }, prober)

  @Test
  fun watermarkScale_aTallOrSquarePicture_isTheTypeSizedFromItsWidth() {
    assertEquals(PortraitScale, watermarkScale(9f / 16f), Tolerance)
    assertEquals(PortraitScale, watermarkScale(1f), Tolerance)
  }

  @Test
  fun watermarkScale_aWidePicture_isTheTypeSizedFromItsHeight() {
    assertEquals(PortraitScale * 9f / 16f, watermarkScale(16f / 9f), Tolerance)
  }

  @Test
  fun overlay_anyCopy_sitsBottomLeftFourPercentIn() =
    runTest {
      val overlay = assertNotNull(watermarks().overlay(video, VhsLook()))

      assertEquals(Corner.BottomStart, overlay.corner)
      assertEquals(0.04f, overlay.margin)
      assertEquals(ImageSource.ofBytes(bytes), overlay.image)
      assertEquals(1f, overlay.opacity)
    }

  @Test
  fun overlay_theOriginalShape_isSizedForTheVideosShape() =
    runTest {
      val overlay = assertNotNull(watermarks().overlay(video, VhsLook()))

      assertEquals(watermarkScale(16f / 9f), overlay.scale, Tolerance)
    }

  @Test
  fun overlay_eachCroppedShape_isSizedForTheCropWithoutReadingTheVideo() =
    runTest {
      PictureShape.entries.mapNotNull { shape -> shape.crop?.let { shape to it.aspect } }.forEach { (shape, aspect) ->
        val overlay = assertNotNull(watermarks().overlay(video, VhsLook(shape = shape)))

        assertEquals(watermarkScale(aspect), overlay.scale, Tolerance)
      }
      assertTrue(prober.probed.isEmpty())
    }

  @Test
  fun overlay_whenThePictureCannotBeRead_isNull() =
    runTest {
      assertNull(watermarks(picture = null).overlay(video, VhsLook()))
    }

  @Test
  fun toEffects_withAWatermark_putsItLastOverTheLookAndTheText() =
    runTest {
      val overlay = assertNotNull(watermarks().overlay(video, VhsLook()))

      val effects = VhsLook(tvGlass = true).toEffects(OnScreenText.PlayAndCounter, overlay)

      assertEquals(overlay, effects.last())
      assertTrue(effects[effects.lastIndex - 1] is Camcorder)
    }

  @Test
  fun toEffects_withoutAWatermark_hasNoOverlay() {
    assertTrue(VhsLook().toEffects(OnScreenText.PlayAndCounter).none { it is ImageOverlay })
  }
}
