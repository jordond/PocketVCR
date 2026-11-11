package app.bekindrewind.ui.kit.snackbar

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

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
}
