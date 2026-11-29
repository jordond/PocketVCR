package com.pocketvcr.designsystem.kit.overlay.snackbar

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SnackbarHostStateTest {
  private val first = SnackbarMessage("first")
  private val second = SnackbarMessage("second")

  @Test
  fun show_whenIdle_showsTheMessage() {
    val state = SnackbarHostState()

    state.show(first)

    assertEquals(first, state.current)
  }

  @Test
  fun show_whileAnotherIsShowing_queuesBehindIt() {
    val state = SnackbarHostState()

    state.show(first)
    state.show(second)

    assertEquals(first, state.current)
  }

  @Test
  fun dismiss_withQueuedMessage_showsTheNext() {
    val state = SnackbarHostState()
    state.show(first)
    state.show(second)

    state.dismiss()

    assertEquals(second, state.current)
  }

  @Test
  fun dismiss_withEmptyQueue_clearsTheCurrent() {
    val state = SnackbarHostState()
    state.show(first)

    state.dismiss()

    assertNull(state.current)
  }

  @Test
  fun pin_twoKinds_areBothUpAtOnce() {
    val state = SnackbarHostState()
    val moved = SnackbarMessage("moved", key = "moved")
    val takenOff = SnackbarMessage("taken off", key = "taken-off")

    state.pin(moved)
    state.pin(takenOff)

    assertEquals(listOf(moved, takenOff), state.pinned.toList())
  }

  @Test
  fun pin_aNewerOfTheSameKind_supersedesInPlaceWithoutALapseAndLeavesTheOtherAlone() {
    val state = SnackbarHostState()
    var lapsed = 0
    val moved = SnackbarMessage("moved", key = "moved", onLapse = { lapsed++ })
    val takenOff = SnackbarMessage("taken off", key = "taken-off")
    val movedAgain = SnackbarMessage("moved again", key = "moved")
    state.pin(moved)
    state.pin(takenOff)

    state.pin(movedAgain)

    assertEquals(listOf(movedAgain, takenOff), state.pinned.toList())
    assertEquals(0, lapsed)
  }

  @Test
  fun lapse_aPinnedMessageThatRanItsTime_closesAndLapsesItOnce() {
    val state = SnackbarHostState()
    var lapsed = 0
    val moved = SnackbarMessage("moved", key = "moved", onLapse = { lapsed++ })
    state.pin(moved)

    state.lapse(moved)
    state.lapse(moved)

    assertEquals(emptyList(), state.pinned.toList())
    assertEquals(1, lapsed)
  }

  @Test
  fun dismiss_aMessageThatIsNoLongerCurrent_leavesTheNextOneUp() {
    val state = SnackbarHostState()
    state.show(first)
    state.show(second)
    state.dismiss(first)

    state.dismiss(first)

    assertEquals(second, state.current)
  }

  @Test
  fun dismiss_theCurrentMessage_showsTheNext() {
    val state = SnackbarHostState()
    state.show(first)
    state.show(second)

    state.dismiss(first)

    assertEquals(second, state.current)
  }

  @Test
  fun kinds_afterAMessageClosesAndLeaves_keepsThePlaceUntilReleased() {
    val state = SnackbarHostState()
    val moved = SnackbarMessage("moved", key = "moved")
    state.pin(moved)
    state.unpin(moved)

    assertEquals(listOf<Any>("moved"), state.kinds.toList())

    state.release("moved")

    assertEquals(emptyList(), state.kinds.toList())
  }

  @Test
  fun release_aKindThatIsPinnedAgainMeanwhile_keepsThePlace() {
    val state = SnackbarHostState()
    val moved = SnackbarMessage("moved", key = "moved")
    state.pin(moved)
    state.unpin(moved)
    state.pin(SnackbarMessage("moved again", key = "moved"))

    state.release("moved")

    assertEquals(listOf<Any>("moved"), state.kinds.toList())
  }

  @Test
  fun pin_twoMessagesOfOneKind_giveOnePlace() {
    val state = SnackbarHostState()

    state.pin(SnackbarMessage("a", key = "moved"))
    state.pin(SnackbarMessage("b", key = "moved"))

    assertEquals(listOf<Any>("moved"), state.kinds.toList())
  }

  @Test
  fun unpin_aMessageStillUp_saysSoOnce() {
    val state = SnackbarHostState()
    val moved = SnackbarMessage("moved", key = "moved")
    state.pin(moved)

    assertTrue(state.unpin(moved))
    assertFalse(state.unpin(moved))
  }

  @Test
  fun unpin_aMessageThatLapsedWhileFading_saysItWasNotUp() {
    val state = SnackbarHostState()
    val moved = SnackbarMessage("moved", key = "moved")
    state.pin(moved)
    state.lapse(moved)

    assertFalse(state.unpin(moved))
  }

  @Test
  fun dismiss_aMessageThatAlreadyClosed_saysItWasNotUp() {
    val state = SnackbarHostState()
    state.show(first)
    state.show(second)
    state.dismiss(first)

    assertFalse(state.dismiss(first))
    assertEquals(second, state.current)
  }

  @Test
  fun drop_aPinnedMessage_takesItDownWithoutALapseAndLeavesTheOtherKinds() {
    val state = SnackbarHostState()
    var lapsed = false
    state.pin(SnackbarMessage("Order changed", key = "moved", onLapse = { lapsed = true }))
    state.pin(SnackbarMessage("Video taken off the tape", key = "taken-off"))

    state.drop("moved")

    assertEquals(listOf<Any?>("taken-off"), state.pinned.map { it.key })
    assertEquals(false, lapsed)
  }
}
