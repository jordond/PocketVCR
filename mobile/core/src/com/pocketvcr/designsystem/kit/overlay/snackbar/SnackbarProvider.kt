package com.pocketvcr.designsystem.kit.overlay.snackbar

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier

internal interface SnackbarProvider {
  fun show(
    message: String,
    actionLabel: String? = null,
    onAction: () -> Unit = {},
    duration: SnackbarDuration = SnackbarDuration.Short,
  )
}

private val LocalSnackbarProvider: ProvidableCompositionLocal<SnackbarProvider> =
  staticCompositionLocalOf { error("SnackbarProvider not provided") }

@Composable
internal fun SnackbarProvider(
  modifier: Modifier = Modifier,
  state: SnackbarHostState = remember { SnackbarHostState() },
  content: @Composable () -> Unit,
) {
  val provider = remember(state) { HostSnackbarProvider(state) }
  CompositionLocalProvider(LocalSnackbarProvider provides provider) {
    Box(modifier) {
      content()
      SnackbarHost(state, Modifier.align(Alignment.BottomCenter))
    }
  }
}

private class HostSnackbarProvider(
  private val state: SnackbarHostState,
) : SnackbarProvider {
  override fun show(
    message: String,
    actionLabel: String?,
    onAction: () -> Unit,
    duration: SnackbarDuration,
  ) {
    state.show(SnackbarMessage(message, actionLabel, onAction, duration))
  }
}
