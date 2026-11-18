package com.pocketvcr.core.platform.media.filmstrip

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.domain.look.PictureRatio
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FrameSizeTest {
  private val wide = PictureRatio(16, 9)
  private val ratios = listOf(PictureRatio(16, 9), PictureRatio(4, 3), PictureRatio(1, 1), PictureRatio(9, 16))

  @Test
  fun frameSize_mixedSizes_doesNotDependOnTheirOrder() {
    val sizes = listOf(IntSize(160, 90), IntSize(320, 180), IntSize(640, 480))

    val size = frameSizeOf(wide, sizes, cropped = false)

    assertEquals(size, frameSizeOf(wide, sizes.reversed(), cropped = false))
    assertEquals(IntSize(854, 480), size)
  }

  @Test
  fun frameSize_aWidePart_isAsWideAsTheFrame() {
    assertEquals(IntSize(640, 360), frameSizeOf(wide, listOf(IntSize(640, 360)), cropped = false))
    assertEquals(IntSize(600, 450), frameSizeOf(PictureRatio(4, 3), listOf(IntSize(600, 200)), cropped = false))
  }

  @Test
  fun frameSize_aCroppedPart_isTheCutPicture() {
    assertEquals(IntSize(360, 360), frameSizeOf(PictureRatio(1, 1), listOf(IntSize(640, 360)), cropped = true))
    assertEquals(IntSize(360, 360), frameSizeOf(PictureRatio(1, 1), listOf(IntSize(360, 640)), cropped = true))
  }

  @Test
  fun frameSize_fourByThreeCutFromATallPart_doesNotComeOutAPixelShort() {
    assertEquals(IntSize(182, 136), frameSizeOf(PictureRatio(4, 3), listOf(IntSize(180, 320)), cropped = true))
  }

  @Test
  fun frameSize_aHugePart_stopsAtACopysShortSide() {
    assertEquals(IntSize(1920, 1080), frameSizeOf(wide, listOf(IntSize(3840, 2160)), cropped = false))
    assertEquals(IntSize(1080, 1920), frameSizeOf(PictureRatio(9, 16), listOf(IntSize(2160, 3840)), cropped = false))
  }

  @Test
  fun frameSize_noSizes_isUnknown() {
    assertNull(frameSizeOf(wide, emptyList(), cropped = false))
    assertNull(frameSizeOf(wide, listOf(IntSize(0, 0)), cropped = false))
  }

  @Test
  fun frameSize_everySizeAndShape_isEvenInRatioWithinAPixelAndHoldsEveryPart() {
    for (ratio in ratios) {
      for (cropped in listOf(false, true)) {
        for (width in 90..2200 step 37) {
          for (height in 90..2200 step 41) {
            val size = checkNotNull(frameSizeOf(ratio, listOf(IntSize(width, height)), cropped))
            val where = "$ratio ${width}x$height cropped=$cropped gives $size"
            assertTrue(
              kotlin.math.abs(size.width.toLong() * ratio.height - size.height.toLong() * ratio.width) <= ratio.height,
              where,
            )
            assertTrue(size.width % 2 == 0 && size.height % 2 == 0, where)
            val shortSide = minOf(size.width, size.height)
            assertTrue(shortSide <= 1080, where)
            if (shortSide < 1080 - 2) {
              // Nothing is upscaled: the part fits the frame at its own size.
              val widerThanFrame = width.toLong() * ratio.height >= height.toLong() * ratio.width
              val fitsAcross = if (widerThanFrame == cropped) height else width
              val across = if (widerThanFrame == cropped) size.height else size.width
              assertTrue(across >= fitsAcross, where)
            }
          }
        }
      }
    }
  }

  @Test
  fun frameSize_phoneScreenSizes_stayCloseToTheCapAndInTheirRatio() {
    val phones =
      listOf(
        IntSize(1170, 2532),
        IntSize(1284, 2778),
        IntSize(1179, 2556),
        IntSize(1290, 2796),
        IntSize(2160, 3840),
        IntSize(1080, 2400),
        IntSize(886, 1920),
        IntSize(480, 854),
      )
    for (phone in phones) {
      val ratio = PictureRatio(phone.width, phone.height)
      val size = checkNotNull(frameSizeOf(ratio, listOf(phone), cropped = false))
      val where = "$phone gives $size"
      assertTrue(size.width % 2 == 0 && size.height % 2 == 0, where)
      assertTrue(
        kotlin.math.abs(size.width.toLong() * ratio.height - size.height.toLong() * ratio.width) <= ratio.height,
        where,
      )
      // As wide as the part or the cap allows, give or take the even rounding, and not 28% under it.
      assertTrue(size.width >= minOf(phone.width, 1080) - 2, where)
      assertTrue(size.width <= 1080, where)
    }
  }

  @Test
  fun cutRegion_everySizeAndShape_isEvenInRatioAndInsideThePicture() {
    for (ratio in ratios) {
      for (width in 90..700 step 13) {
        for (height in 90..700 step 17) {
          val cut = checkNotNull(cutRegion(IntSize(width, height), ratio))
          val where = "$ratio ${width}x$height gives $cut"
          assertTrue(
            cut.size.width % 2 == 0 && cut.size.height % 2 == 0 && cut.left % 2 == 0 && cut.top % 2 == 0,
            where,
          )
          assertTrue(cut.left + cut.size.width <= width && cut.top + cut.size.height <= height, where)
          assertEquals(cut.size.width.toLong() * ratio.height, cut.size.height.toLong() * ratio.width, where)
        }
      }
    }
  }

  @Test
  fun cutRegion_asARect_truncatesBackToTheWholeSize() {
    val picture = IntSize(180, 320)
    val cut = checkNotNull(cutRegion(picture, PictureRatio(4, 3)))

    val rect = cut.toRect(picture)

    assertEquals(cut.size.width, (picture.width * (rect.right - rect.left)).toInt())
    assertEquals(cut.size.height, (picture.height * (rect.bottom - rect.top)).toInt())
  }
}
