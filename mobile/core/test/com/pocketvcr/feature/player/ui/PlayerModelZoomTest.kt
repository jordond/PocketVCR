package com.pocketvcr.feature.player.ui

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.model.look.PictureShape
import com.pocketvcr.core.model.look.TallTube
import com.pocketvcr.core.model.look.VhsLook
import com.pocketvcr.core.model.look.WideTube
import com.pocketvcr.core.model.settings.AppSettings
import com.pocketvcr.core.model.tape.PartId
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The player's video is 1920x1080 ([PlayableProbe]), which leaves a 4:3 tube and a 3:4 one something to fill.
 */
class PlayerModelZoomTest : PlayerModelTestBase() {
  private val a = PartId("a")
  private val b = PartId("b")
  private val wide = IntSize(1920, 1080)
  private val upright = IntSize(1080, 1920)

  @Test
  fun toggleZoom_onAVideoThatDoesNotFillTheTube_cropsTheScreenToIt() =
    test {
      val model = model()
      assertEquals(PlayerZoomKey.Off, model.state.value.zoomKey)
      assertNull(deck.screenCrop)

      model.toggleZoom()
      runCurrent()

      assertEquals(PlayerZoomKey.On, model.state.value.zoomKey)
      assertEquals(WideTube, deck.screenCrop)
      assertEquals(WideTube.aspect, model.state.value.shownAspect)
    }

  @Test
  fun toggleZoom_again_fitsThePictureAgain() =
    test {
      val model = model()
      model.toggleZoom()
      runCurrent()

      model.toggleZoom()
      runCurrent()

      assertEquals(PlayerZoomKey.Off, model.state.value.zoomKey)
      assertNull(deck.screenCrop)
      assertEquals(16f / 9f, model.state.value.shownAspect)
    }

  @Test
  fun toggleZoom_isTheTelevisionsAndIsKeptForTheNextTape() =
    test {
      val model = model()

      model.toggleZoom()
      runCurrent()

      assertTrue(settings.settings.value.zoom)
      assertEquals(VhsLook(), stored.look)
    }

  @Test
  fun insert_withZoomLeftOn_playsTheTapeFillingTheTube() =
    test {
      settings.settings.value = AppSettings(zoom = true)

      val model = model()

      assertEquals(PlayerZoomKey.On, model.state.value.zoomKey)
      assertEquals(WideTube, deck.screenCrop)
    }

  @Test
  fun toggleZoom_showsWhatItDidOnTheDisplayForAMoment() =
    test {
      val model = model()

      model.toggleZoom()
      advanceTimeBy(ZoomHold - OneTick)
      assertTrue(model.state.value.chrome.zoomShown)
      advanceTimeBy(OneTick)
      runCurrent()

      assertFalse(model.state.value.chrome.zoomShown)
    }

  @Test
  fun toggleZoom_onAPictureCroppedToTheTubesShape_isDeadAndDoesNothing() =
    test {
      val model = model(look = VhsLook(shape = PictureShape.FourByThree))
      assertEquals(PlayerZoomKey.Dead, model.state.value.zoomKey)

      model.toggleZoom()
      runCurrent()

      assertFalse(model.state.value.chrome.zoom)
      assertFalse(model.state.value.chrome.zoomShown)
      assertFalse(settings.settings.value.zoom)
      assertNull(deck.screenCrop)
    }

  @Test
  fun zoomKey_leftOnOverAPictureThatFillsTheTube_isDeadAndCropsNothing() =
    test {
      settings.settings.value = AppSettings(zoom = true)

      val model = model(look = VhsLook(shape = PictureShape.FourByThree))

      assertEquals(PlayerZoomKey.Dead, model.state.value.zoomKey)
      assertNull(deck.screenCrop)
      assertEquals(4f / 3f, model.state.value.shownAspect)
    }

  @Test
  fun zoomKey_whenEveryVideoIsAlreadyTheTubesShape_isDead() {
    val state =
      PlayerModel.State(
        tape =
          PlayerTapeState(
            playing = listOf(a, b),
            sizes = mapOf(a to IntSize(640, 480), b to IntSize(1440, 1080)),
          ),
      )

    assertEquals(PlayerZoomKey.Dead, state.zoomKey)
    assertEquals(PlayerZoomKey.Off, state.copy(chrome = PlayerChromeState(tube = TallTube)).zoomKey)
  }

  @Test
  fun zoomKey_whenOneVideoOfSeveralIsAnotherShape_isLive() {
    val state =
      PlayerModel.State(
        tape =
          PlayerTapeState(
            playing = listOf(a, b),
            sizes =
              mapOf(
                a to IntSize(640, 480),
                b to upright,
              ),
          ),
      )

    assertEquals(PlayerZoomKey.Off, state.zoomKey)
  }

  @Test
  fun zoomKey_onATapeOfSeveralWithASizeUnknown_isDeadAsItCannotBeCut() {
    val state =
      PlayerModel.State(
        chrome = PlayerChromeState(zoom = true),
        tape = PlayerTapeState(playing = listOf(a, b), sizes = mapOf(a to wide)),
      )

    assertEquals(PlayerZoomKey.Dead, state.zoomKey)
    assertNull(state.screenCrop)
  }

  @Test
  fun zoomKey_beforeTheVideosAreKnown_goesByTheTapesFrame() {
    assertEquals(PlayerZoomKey.Dead, PlayerModel.State(tape = PlayerTapeState(pictureAspect = 4f / 3f)).zoomKey)
    assertEquals(PlayerZoomKey.Off, PlayerModel.State(tape = PlayerTapeState(pictureAspect = 9f / 16f)).zoomKey)
  }

  @Test
  fun zoomKey_onAShapeThatIsNotTheTubes_cutsTheVideoToTheTubeInItsPlace() {
    val state =
      PlayerModel.State(
        chrome = PlayerChromeState(zoom = true),
        look = VhsLook(shape = PictureShape.Vertical),
        tape = PlayerTapeState(playing = listOf(a), sizes = mapOf(a to wide)),
      )

    assertEquals(PlayerZoomKey.On, state.zoomKey)
    assertEquals(WideTube, state.cropOnScreen)
    assertEquals(9f / 16f, state.shapedAspect)
    assertEquals(WideTube.aspect, state.shownAspect)
  }

  @Test
  fun fullscreen_dropsTheScreenCropAndLeavingItPutsItBack() =
    test {
      val model = model()
      model.toggleZoom()
      runCurrent()

      model.fullscreen(true)
      runCurrent()
      assertNull(deck.screenCrop)
      assertEquals(16f / 9f, model.state.value.shownAspect)
      assertTrue(model.state.value.chrome.zoom)

      model.fullscreen(false)
      runCurrent()
      assertEquals(WideTube, deck.screenCrop)
    }

  @Test
  fun toggleZoom_inFullscreen_doesNothing() =
    test {
      val model = model()
      model.fullscreen(true)

      model.toggleZoom()
      runCurrent()

      assertFalse(model.state.value.chrome.zoom)
    }

  @Test
  fun stand_tallWithZoomOn_cropsTheScreenToTheTallTube() =
    test {
      val model = model()
      model.toggleZoom()
      runCurrent()

      model.stand(tall = true)
      runCurrent()

      assertEquals(TallTube, deck.screenCrop)
      assertEquals(TallTube.aspect, model.state.value.shownAspect)

      model.stand(tall = false)
      runCurrent()

      assertEquals(listOf(null, WideTube, TallTube, WideTube), deck.screenCrops)
    }

  @Test
  fun stand_withZoomOff_cropsNothing() =
    test {
      val model = model()

      model.stand(tall = true)
      runCurrent()

      assertNull(deck.screenCrop)
      assertEquals(16f / 9f, model.state.value.shownAspect)
    }
}
