package com.pocketvcr.ui.kit.snackbar

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import com.pocketvcr.ui.locals.LocalReducedMotion
import com.pocketvcr.ui.theme.Motion
import com.pocketvcr.ui.theme.Theme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlin.time.Duration

enum class SnackbarDuration(
  val millis: Long,
) {
  Short(4_000),
  Long(8_000),
}

@Immutable
data class SnackbarMessage(
  val text: String,
  val actionLabel: String? = null,
  val onAction: () -> Unit = {},
  val duration: SnackbarDuration = SnackbarDuration.Short,
  /** Called when the message closes without its action having been taken. */
  val onLapse: () -> Unit = {},
  /** Messages with the same non-null key stand for one thing, so [SnackbarHostState.pin] keeps only the newest. */
  val key: Any? = null,
  /**
   * How long it stays when that is not one of the [duration]s. A pinned message with
   * [Duration.INFINITE] has no time of its own: whoever pinned it keeps its time, and takes it
   * down with [SnackbarHostState.drop].
   */
  val timeout: Duration? = null,
) {
  val millis: Long
    get() = timeout?.inWholeMilliseconds ?: duration.millis
}

@Stable
class SnackbarHostState {
  private val queue = ArrayDeque<SnackbarMessage>()

  var current: SnackbarMessage? by mutableStateOf(null)
    private set

  fun show(message: SnackbarMessage) {
    if (current == null) current = message else queue.addLast(message)
  }

  private val pins = mutableStateListOf<SnackbarMessage>()
  private val placed = mutableStateListOf<Any>()

  /**
   * The kinds that have a place, in the order they first came. A kind keeps its place after its
   * message closes, so that the message can leave with its motion, until [release] is called.
   */
  val kinds: List<Any>
    get() = placed

  /** Messages that are kept up beside the rest, each with its own time, one for each [SnackbarMessage.key]. */
  val pinned: List<SnackbarMessage>
    get() = pins

  /**
   * Shows [message] beside what is showing, from now. One with the same key is superseded in place,
   * without a lapse, since the newer message stands for it. Which of several kinds of message is
   * up never depends on the others, so none is hidden for as long as another keeps changing.
   */
  fun pin(message: SnackbarMessage) {
    val key = requireNotNull(message.key) { "A pinned message needs a key." }
    if (key !in placed) placed.add(key)
    val at = pins.indexOfFirst { it.key == message.key }
    if (at < 0) pins.add(message) else pins[at] = message
  }

  /**
   * Takes down the pinned message of [key], if one is up, without a lapse: what it offered ended
   * elsewhere.
   */
  fun drop(key: Any) {
    pins.removeAll { it.key == key }
  }

  /** Closes a pinned [message] that has run its time. */
  internal fun lapse(message: SnackbarMessage) {
    if (pins.remove(message)) message.onLapse()
  }

  /**
   * Closes a pinned [message] whose action was taken. False when it was no longer up, as when it
   * lapsed while fading, so that its action is not taken after its lapse.
   */
  internal fun unpin(message: SnackbarMessage): Boolean = pins.remove(message)

  /** Gives up the place of [kind] once nothing of it is up and its message has finished leaving. */
  internal fun release(kind: Any) {
    if (pins.none { it.key == kind }) placed.remove(kind)
  }

  fun dismiss() {
    current = queue.removeFirstOrNull()
  }

  /**
   * Closes [message] if it is the one showing, and says whether it was. A message that is fading
   * out can still be tapped, and its tap must neither close the one that came after it nor take
   * an action after it closed.
   */
  internal fun dismiss(message: SnackbarMessage): Boolean {
    if (current !== message) return false
    dismiss()
    return true
  }
}

@Composable
fun SnackbarHost(
  state: SnackbarHostState,
  modifier: Modifier = Modifier,
) {
  val current = state.current
  LaunchedEffect(current) {
    if (current != null) {
      delay(current.millis)
      current.onLapse()
      state.dismiss()
    }
  }

  state.pinned.forEach { message ->
    key(message.key) {
      LaunchedEffect(message) {
        delay(message.millis)
        state.lapse(message)
      }
    }
  }

  Column(
    modifier = modifier.safeDrawingPadding().padding(Theme.spacing.screenSide),
    verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    state.kinds.forEach { kind ->
      key(kind) {
        Shown(
          message = state.pinned.firstOrNull { it.key == kind },
          onGone = { state.release(kind) },
          onAction = { message -> if (state.unpin(message)) message.onAction() },
        )
      }
    }
    Shown(current, onGone = {}) { message -> if (state.dismiss(message)) message.onAction() }
  }
}

/** One place for a message, which comes and goes with motion and is announced when it comes. */
@Composable
private fun Shown(
  message: SnackbarMessage?,
  onGone: () -> Unit,
  onAction: (SnackbarMessage) -> Unit = {},
) {
  val reduced = LocalReducedMotion.current
  AnimatedContent(
    targetState = message,
    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    transitionSpec = {
      if (reduced) {
        EnterTransition.None togetherWith ExitTransition.None
      } else {
        (fadeIn(tween(Motion.Base)) + slideInVertically(tween(Motion.Base, easing = Motion.EaseOut)) { it })
          .togetherWith(
            fadeOut(tween(Motion.Fast)) + slideOutVertically(tween(Motion.Fast, easing = Motion.EaseIn)) { it },
          )
      }
    },
    contentAlignment = Alignment.BottomCenter,
    label = "Snackbar",
  ) { shown ->
    if (shown != null) {
      Snackbar(message = shown.text, actionLabel = shown.actionLabel, onAction = { onAction(shown) })
    } else {
      LaunchedEffect(Unit) {
        snapshotFlow {
          transition.currentState == EnterExitState.Visible &&
            transition.targetState == EnterExitState.Visible
        }.first { it }
        onGone()
      }
    }
  }
}

@Preview
@Composable
private fun SnackbarHostPreview() {
  Theme {
    val state =
      remember { SnackbarHostState().apply { show(SnackbarMessage("Tape thrown out", actionLabel = "Undo")) } }
    Box(Modifier.fillMaxWidth().background(Theme.colors.ground), contentAlignment = Alignment.BottomCenter) {
      SnackbarHost(state)
    }
  }
}

@Preview
@Composable
private fun SnackbarHostStackedPreview() {
  Theme {
    val state =
      remember {
        SnackbarHostState().apply {
          pin(SnackbarMessage("Order changed", actionLabel = "Undo", key = "moved"))
          pin(SnackbarMessage("2 videos taken off the tape", actionLabel = "Undo", key = "taken-off"))
          show(SnackbarMessage("The tape's label still shows the old start.", actionLabel = "Update label"))
        }
      }
    Box(Modifier.fillMaxWidth().background(Theme.colors.ground), contentAlignment = Alignment.BottomCenter) {
      SnackbarHost(state)
    }
  }
}
