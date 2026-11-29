package com.pocketvcr.designsystem.kit.overlay.snackbar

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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.designsystem.motion.LocalReducedMotion
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Motion
import com.pocketvcr.designsystem.theme.Theme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlin.time.Duration

internal enum class SnackbarDuration(
  val millis: Long,
) {
  Short(4_000),
  Long(8_000),
}

@Immutable
internal data class SnackbarMessage(
  val text: String,
  val actionLabel: String? = null,
  val onAction: () -> Unit = {},
  val duration: SnackbarDuration = SnackbarDuration.Short,
  /**
   * Called when the message closes without its action having been taken.
   */
  val onLapse: () -> Unit = {},
  /**
   * Messages with the same non-null key stand for one thing, so [SnackbarHostState.pin] keeps only the newest.
   */
  val key: Any? = null,
  /**
   * Overrides [duration]. A pinned message with [Duration.INFINITE] is taken down by whoever pinned it, with
   * [SnackbarHostState.drop].
   */
  val timeout: Duration? = null,
) {
  val millis: Long
    get() = timeout?.inWholeMilliseconds ?: duration.millis
}

@Stable
internal class SnackbarHostState {
  private val queue = ArrayDeque<SnackbarMessage>()

  var current: SnackbarMessage? by mutableStateOf(null)
    private set

  fun show(message: SnackbarMessage) {
    if (current == null) current = message else queue.addLast(message)
  }

  private val pins = mutableStateListOf<SnackbarMessage>()
  private val placed = mutableStateListOf<Any>()

  /**
   * A kind keeps its place after its message closes, so it can leave with its motion, until [release].
   */
  val kinds: List<Any>
    get() = placed

  val pinned: List<SnackbarMessage>
    get() = pins

  /**
   * Shows [message] beside what is showing, with its own time. One with the same key is superseded in
   * place without a lapse. No kind waits on another, so none is hidden while another keeps changing.
   */
  fun pin(message: SnackbarMessage) {
    val key = requireNotNull(message.key) { "A pinned message needs a key." }
    if (key !in placed) placed.add(key)
    val at = pins.indexOfFirst { it.key == message.key }
    if (at < 0) pins.add(message) else pins[at] = message
  }

  /**
   * Takes down the pinned message of [key] without a lapse: what it offered ended elsewhere.
   */
  fun drop(key: Any) {
    pins.removeAll { it.key == key }
  }

  internal fun lapse(message: SnackbarMessage) {
    if (pins.remove(message)) message.onLapse()
  }

  /**
   * Gives false when [message] lapsed while fading, so its action is not taken after its lapse.
   */
  internal fun unpin(message: SnackbarMessage): Boolean = pins.remove(message)

  /**
   * Call once the message of [kind] has finished leaving. The place stays while a message of it is up.
   */
  internal fun release(kind: Any) {
    if (pins.none { it.key == kind }) placed.remove(kind)
  }

  fun dismiss() {
    current = queue.removeFirstOrNull()
  }

  /**
   * Closes [message] only if it is the one showing. A message fading out can still be tapped, and its
   * tap must neither close the one after it nor take an action after it closed.
   */
  internal fun dismiss(message: SnackbarMessage): Boolean {
    if (current !== message) return false
    dismiss()
    return true
  }
}

@Composable
internal fun SnackbarHost(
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

private class PreviewSnackbarHost(
  val stacked: Boolean = false,
  val ground: Ground = Ground.Paper,
)

private class SnackbarHostProvider : PreviewParameterProvider<PreviewSnackbarHost> {
  override val values =
    sequenceOf(
      PreviewSnackbarHost(),
      PreviewSnackbarHost(stacked = true),
      PreviewSnackbarHost(stacked = true, ground = Ground.Night),
    )
}

@Preview
@Composable
private fun SnackbarHostPreview(
  @PreviewParameter(SnackbarHostProvider::class) host: PreviewSnackbarHost,
) {
  PreviewTheme(host.ground, fillWindow = false) {
    val state =
      remember(host) {
        SnackbarHostState().apply {
          if (host.stacked) {
            pin(SnackbarMessage("Order changed", actionLabel = "Undo", key = "moved"))
            pin(SnackbarMessage("2 videos taken off the tape", actionLabel = "Undo", key = "taken-off"))
            show(SnackbarMessage("The tape's label still shows the old start.", actionLabel = "Update label"))
          } else {
            show(SnackbarMessage("Tape thrown out", actionLabel = "Undo"))
          }
        }
      }
    SnackbarHost(state)
  }
}

@LargeTextPreview
@Composable
private fun SnackbarHostLargeTextPreview(
  @PreviewParameter(SnackbarHostProvider::class) host: PreviewSnackbarHost,
) = SnackbarHostPreview(host)
