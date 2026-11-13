package app.bekindrewind.feature.deck.ui

import app.bekindrewind.core.domain.deck.DeckButton
import app.bekindrewind.core.domain.deck.Transport
import app.bekindrewind.ui.components.TransportButton
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class PlayerModelFullscreenTest : PlayerModelTestBase() {
  @Test
  fun fullscreen_withNoInput_hidesTheControlsAfterThreeSeconds() =
    test {
      val model = model()

      model.fullscreen(true)
      assertTrue(model.state.value.fullscreen)
      advanceTimeBy(PlayerModel.ControlsHold - Tick)
      assertTrue(model.state.value.controlsVisible)
      advanceTimeBy(Tick)
      runCurrent()

      assertFalse(model.state.value.controlsVisible)
    }

  @Test
  fun showControls_afterTheyHid_bringsThemBackAndHidesThemAgain() =
    test {
      val model = model()
      model.fullscreen(true)
      advanceTimeBy(PlayerModel.ControlsHold + Tick)

      model.showControls()
      assertTrue(model.state.value.controlsVisible)
      advanceTimeBy(PlayerModel.ControlsHold + Tick)

      assertFalse(model.state.value.controlsVisible)
    }

  @Test
  fun press_inFullscreen_keepsTheControlsForThreeMoreSeconds() =
    test {
      val model = model()
      model.fullscreen(true)
      advanceTimeBy(2.seconds)

      model.press(TransportButton.PlayPause)
      advanceTimeBy(2.seconds)

      assertTrue(model.state.value.controlsVisible)
    }

  @Test
  fun hold_inFullscreen_keepsTheControlsWhileHeld() =
    test {
      val model = model()
      become(Transport.Playing)
      model.fullscreen(true)

      model.hold(TransportButton.FastForward, held = true)
      advanceTimeBy(1.minutes)

      assertTrue(model.state.value.controlsVisible)
    }

  @Test
  fun controls_outsideFullscreen_neverHide() =
    test {
      val model = model()

      model.showControls()
      advanceTimeBy(1.minutes)

      assertTrue(model.state.value.controlsVisible)
    }

  @Test
  fun back_inFullscreen_leavesFullscreenAndKeepsTheTape() =
    test {
      val model = model()
      model.fullscreen(true)

      model.back()
      runCurrent()

      assertFalse(model.state.value.fullscreen)
      assertTrue(model.state.value.controlsVisible)
      assertTrue(deck.calls.isEmpty())
    }

  @Test
  fun back_onTheTelevision_ejects() =
    test {
      val model = model()

      model.back()
      runCurrent()

      assertEquals(listOf(DeckButton.Eject), pressed)
    }
}
