package com.pocketvcr.feature.deck.ui

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.domain.look.PictureRatio
import com.pocketvcr.core.domain.look.PictureShape
import com.pocketvcr.core.domain.look.TallTube
import com.pocketvcr.core.domain.look.VhsLook
import com.pocketvcr.core.domain.look.WideTube
import com.pocketvcr.core.domain.tape.CropCentre
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The player's video is 1920x1080 ([Playable]), so a 9:16 crop keeps 81/256 of its width. */
@OptIn(ExperimentalCoroutinesApi::class)
class PictureSlideTest : PlayerModelTestBase() {
  private val kept = (9f / 16f) / (16f / 9f)

  @Test
  fun cropCut_aWideVideoCutUpright_slidesAcross() {
    val cut = checkNotNull(cropCut(IntSize(1920, 1080), PictureRatio(9, 16)))

    assertEquals(SlideAxis.Horizontal, cut.first)
    assertTrue(abs(cut.second - kept) < 0.0001f)
  }

  @Test
  fun cropCut_anUprightVideoCutWide_slidesUpAndDown() {
    val cut = checkNotNull(cropCut(IntSize(1080, 1920), PictureRatio(16, 9)))

    assertEquals(SlideAxis.Vertical, cut.first)
    assertTrue(abs(cut.second - kept) < 0.0001f)
  }

  @Test
  fun cropCut_aVideoAlreadyTheCropsShape_cutsNothing() {
    assertNull(cropCut(IntSize(1920, 1080), PictureRatio(16, 9)))
    assertNull(cropCut(IntSize(0, 0), PictureRatio(16, 9)))
  }

  @Test
  fun slide_onACroppedTape_isTheWayTheCropLeavesVideoOver() =
    test {
      val model = model(look = VhsLook(shape = PictureShape.Vertical))

      assertEquals(Slide(SlideAxis.Horizontal, 9f / 16f), model.state.value.slide)
    }

  @Test
  fun slide_withNoCropOrNothingCut_isNull() =
    test {
      val model = model(look = VhsLook(shape = PictureShape.Original))
      assertNull(model.state.value.slide)

      model.setShape(PictureShape.Widescreen)

      assertNull(model.state.value.slide)
    }

  @Test
  fun slidePicture_toTheRight_movesTheCropLeftOnTheDeckAndStoresItWhenTheFingerLifts() =
    test {
      val model = model(look = VhsLook(shape = PictureShape.Vertical))
      val part = stored.parts.single().id

      model.slidePicture(0.1f)
      runCurrent()

      val expected = CropCentre - 0.1f * kept / (1f - kept)
      assertTrue(abs(deck.crops.getValue(part) - expected) < 0.0001f)
      assertEquals(CropCentre, stored.parts.single().cropAt)

      model.slideEnded()
      runCurrent()

      assertEquals(deck.crops.getValue(part), stored.parts.single().cropAt)
    }

  @Test
  fun slidePicture_pastTheEdgeOfTheVideo_stopsAtIt() =
    test {
      val model = model(look = VhsLook(shape = PictureShape.Vertical))
      val part = stored.parts.single().id

      model.slidePicture(-5f)

      assertEquals(1f, deck.crops.getValue(part))
    }

  @Test
  fun slidePicture_onATapeThatIsNotCropped_movesNothing() =
    test {
      val model = model(look = VhsLook(shape = PictureShape.Original))

      model.slidePicture(0.3f)
      model.slideEnded()
      runCurrent()

      assertTrue(deck.crops.isEmpty())
      assertEquals(CropCentre, stored.parts.single().cropAt)
    }

  @Test
  fun slide_underZoom_isTheWayTheTubeLeavesVideoOver() =
    test {
      val model = model(look = VhsLook(shape = PictureShape.Original))

      model.toggleZoom()

      assertEquals(Slide(SlideAxis.Horizontal, WideTube.aspect), model.state.value.slide)

      model.stand(tall = true)

      assertEquals(Slide(SlideAxis.Horizontal, TallTube.aspect), model.state.value.slide)
    }

  @Test
  fun slidePicture_underZoom_movesTheVideoUnderTheTubesCut() =
    test {
      val model = model(look = VhsLook(shape = PictureShape.Vertical))
      val part = stored.parts.single().id
      model.toggleZoom()
      val keptByTheTube = WideTube.aspect / (16f / 9f)

      model.slidePicture(0.1f)
      runCurrent()

      val expected = CropCentre - 0.1f * keptByTheTube / (1f - keptByTheTube)
      assertTrue(abs(deck.crops.getValue(part) - expected) < 0.0001f)
    }
}
