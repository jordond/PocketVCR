package com.pocketvcr.ui.kit.snackbar

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.pocketvcr.ui.theme.Motion
import com.pocketvcr.ui.theme.Theme
import kotlinx.coroutines.delay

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
)

@Stable
class SnackbarHostState {
  private val queue = ArrayDeque<SnackbarMessage>()

  var current: SnackbarMessage? by mutableStateOf(null)
    private set

  fun show(message: SnackbarMessage) {
    if (current == null) current = message else queue.addLast(message)
  }

  fun dismiss() {
    current = queue.removeFirstOrNull()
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
      delay(current.duration.millis)
      current.onLapse()
      state.dismiss()
    }
  }

  AnimatedContent(
    targetState = current,
    modifier = modifier.safeDrawingPadding().padding(Theme.spacing.screenSide),
    transitionSpec = {
      (fadeIn(tween(Motion.Base)) + slideInVertically(tween(Motion.Base, easing = Motion.EaseOut)) { it })
        .togetherWith(
          fadeOut(tween(Motion.Fast)) + slideOutVertically(tween(Motion.Fast, easing = Motion.EaseIn)) { it },
        )
    },
    contentAlignment = Alignment.BottomCenter,
    label = "Snackbar",
  ) { message ->
    if (message != null) {
      Snackbar(
        message = message.text,
        actionLabel = message.actionLabel,
        onAction = {
          message.onAction()
          state.dismiss()
        },
      )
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
