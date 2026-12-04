package com.pocketvcr.core.platform.media.filmstrip

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.model.look.PictureRatio
import com.pocketvcr.core.model.look.TallTube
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
  fun frameSize_theTallTube_isCutFromUprightAndFromWideParts() {
    assertEquals(IntSize(180, 240), frameSizeOf(TallTube, listOf(IntSize(180, 320)), cropped = true))
    assertEquals(IntSize(136, 180), frameSizeOf(TallTube, listOf(IntSize(320, 180)), cropped = true))
    assertEquals(IntSize(180, 240), frameSizeOf(TallTube, listOf(IntSize(320, 180), IntSize(180, 320)), cropped = true))
  }

  @Test
  fun frameSize_aHugePart_stopsAtACopysShortSide() {
    assertEquals(IntSize(1920, 1080), frameSizeOf(wide, listOf(IntSize(3840, 2160)), cropped = false))
    assertEquals(IntSize(1080, 1920), frameSizeOf(PictureRatio(9, 16), listOf(IntSize(2160, 3840)), cropped = false))
  }

  @Test
  fun frameSize_aTapeOfTallScreenRecordings_isOver2160TallAndOnly1080Wide() {
    // The cap is on the short side, so the frame's height says nothing about 4K.
    val size = frameSizeOf(PictureRatio(1179, 2556), listOf(IntSize(1179, 2556)), cropped = false)

    assertEquals(IntSize(1080, 2340), size)
  }

  @Test
  fun cutHeight_withNoCrop_isTheVideosOwnAndNeverCapped() {
    assertEquals(2160, cutHeight(IntSize(3840, 2160), crop = null))
    assertEquals(3840, cutHeight(IntSize(2160, 3840), crop = null))
  }

  @Test
  fun cutHeight_aCropFromTheSides_keepsTheHeight() {
    assertEquals(2160, cutHeight(IntSize(3840, 2160), PictureRatio(4, 3)))
    assertEquals(2160, cutHeight(IntSize(3840, 2160), PictureRatio(1, 1)))
    assertEquals(2160, cutHeight(IntSize(3840, 2160), PictureRatio(9, 16)))
    assertEquals(2160, cutHeight(IntSize(3840, 2160), PictureRatio(16, 9)))
  }

  @Test
  fun cutHeight_aPortraitVideoWithEachCroppingShape_isWhatItsWidthLeaves() {
    val portrait = IntSize(2160, 3840)

    assertEquals(1215, cutHeight(portrait, PictureRatio(16, 9)))
    assertEquals(1620, cutHeight(portrait, PictureRatio(4, 3)))
    assertEquals(2160, cutHeight(portrait, PictureRatio(1, 1)))
    assertEquals(3840, cutHeight(portrait, PictureRatio(9, 16)))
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
  fun cutRegion_zoomed_isThatManyTimesSmallerInTheSameRatioAndPlacedBothWays() {
    val picture = IntSize(1920, 1080)
    val ratio = PictureRatio(4, 3)
    val whole = checkNotNull(cutRegion(picture, ratio))

    val close = checkNotNull(cutRegion(picture, ratio, at = 0f, across = 1f, zoom = 2f))

    assertEquals(IntSize(whole.size.width / 2, whole.size.height / 2), close.size)
    assertEquals(0, close.left)
    assertEquals(picture.height - close.size.height, close.top)
  }

  @Test
  fun cutRegion_zoomedOnAnUprightVideoCutWide_takesAtDownItAndAcrossSideways() {
    val picture = IntSize(1080, 1920)

    val close = checkNotNull(cutRegion(picture, PictureRatio(4, 3), at = 1f, across = 0f, zoom = 2f))

    assertEquals(0, close.left)
    assertEquals(picture.height - close.size.height, close.top)
  }

  @Test
  fun cutRegion_zoomedPastWhatThePictureHolds_keepsOneUnit() {
    val close = checkNotNull(cutRegion(IntSize(20, 16), PictureRatio(4, 3), zoom = 3f))

    assertEquals(IntSize(8, 6), close.size)
  }

  @Test
  fun zoomRegion_isThePicturesOwnShapeInEvenPixelsPlacedBothWays() {
    val picture = IntSize(1918, 1080)

    val close = checkNotNull(zoomRegion(picture, zoom = 2f, at = 1f, across = 0f))

    assertEquals(IntSize(958, 540), close.size)
    assertEquals(picture.width - close.size.width, close.left)
    assertEquals(0, close.top)
    assertNull(zoomRegion(IntSize(4, 4), zoom = 3f))
  }

  @Test
  fun cutRegion_asARect_truncatesBackToTheWholeSize() {
    val picture = IntSize(180, 320)
    val cut = checkNotNull(cutRegion(picture, PictureRatio(4, 3)))

    val rect = cut.toRect(picture)

    assertEquals(cut.size.width, (picture.width * (rect.right - rect.left)).toInt())
    assertEquals(cut.size.height, (picture.height * (rect.bottom - rect.top)).toInt())
  }

  @Test
  fun cutRegion_atEitherEnd_reachesTheEdgesOfThePicture() {
    val picture = IntSize(1920, 1080)
    val ratio = PictureRatio(9, 16)

    val first = checkNotNull(cutRegion(picture, ratio, at = 0f))
    val middle = checkNotNull(cutRegion(picture, ratio))
    val last = checkNotNull(cutRegion(picture, ratio, at = 1f))

    assertEquals(0, first.left)
    assertEquals(662, middle.left)
    assertEquals(picture.width, last.left + last.size.width)
    assertEquals(listOf(12, 12, 12), listOf(first.top, middle.top, last.top))
    assertEquals(middle.size, first.size)
    assertEquals(middle.size, last.size)
  }

  @Test
  fun cutRegion_ofAnUprightVideoCutWide_movesDownIt() {
    val picture = IntSize(1080, 1920)
    val ratio = PictureRatio(16, 9)

    val top = checkNotNull(cutRegion(picture, ratio, at = 0f))
    val bottom = checkNotNull(cutRegion(picture, ratio, at = 1f))

    assertEquals(0, top.top)
    assertEquals(picture.height, bottom.top + bottom.size.height)
    assertEquals(top.left, bottom.left)
  }
}
