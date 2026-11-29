package com.pocketvcr.feature.player.ui

import com.pocketvcr.core.model.deck.DeckButton
import kotlinx.coroutines.test.advanceTimeBy
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PlayerModelRemoteIndexTest : PlayerModelTestBase() {
  @Test
  fun index_forwardAndBack_reachTheDeckWithTheControlsShownAndAClick() =
    test {
      val model = model()
      model.fullscreen(true)
      advanceTimeBy(ControlsHold + OneTick)
      assertFalse(model.state.value.chrome.controlsVisible)

      model.index(forward = true)
      model.index(forward = false)

      assertEquals(listOf(DeckButton.IndexForward, DeckButton.IndexBack), pressed)
      assertTrue(model.state.value.chrome.controlsVisible)
      assertEquals(2, feedback.presses)
    }

  @Test
  fun remoteIndex_aTapeOfSeveral_isLiveAtTheVideosNumber() {
    val state = PlayerModel.State(tape = PlayerTapeState(videos = 5), deck = PlayerDeckState(part = 2))

    assertEquals(RemoteIndex(number = 3, live = true), state.remoteIndex)
  }

  @Test
  fun remoteIndex_duringAnIndexWind_isTheNumberItWindsTo() {
    val state = PlayerModel.State(tape = PlayerTapeState(videos = 5), deck = PlayerDeckState(part = 2, indexTarget = 4))

    assertEquals(RemoteIndex(number = 5, live = true), state.remoteIndex)
  }

  @Test
  fun remoteIndex_atTheLastVideo_isStillLive() {
    val state = PlayerModel.State(tape = PlayerTapeState(videos = 5), deck = PlayerDeckState(part = 4))

    assertEquals(RemoteIndex(number = 5, live = true), state.remoteIndex)
  }

  @Test
  fun remoteIndex_aTapeOfOne_isDeadAtNumberOne() {
    assertEquals(
      RemoteIndex(number = 1, live = false),
      PlayerModel.State(tape = PlayerTapeState(videos = 1)).remoteIndex,
    )
  }

  @Test
  fun remoteIndex_anInsertedTapeOfSeveralNotYetKnown_isLiveWithTheTapesCount() {
    val state = PlayerModel.State(tape = PlayerTapeState(videos = 2))

    assertEquals(2, state.videoCount)
    assertEquals(RemoteIndex(number = 1, live = true), state.remoteIndex)
  }

  @Test
  fun remoteIndex_withNothingInYet_isNotDeadForWantOfAKnownCount() {
    assertTrue(PlayerModel.State().remoteIndex.live)
  }
}
