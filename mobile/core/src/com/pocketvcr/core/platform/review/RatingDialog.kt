package com.pocketvcr.core.platform.review

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.flow.Flow

internal interface RatingDialog {
  /**
   * True once the store was asked. Whether its dialog showed is never known.
   */
  suspend fun ask(): Boolean
}

/**
 * Null on desktop and web.
 */
@Composable
internal expect fun rememberRatingDialog(): RatingDialog?

/**
 * Asks the store on each of [requests] and calls [onAsked] once asked. Collects only while the app is in
 * front, so a request in the background is dropped and leaving the front cancels an ask under way.
 */
@Composable
internal fun RatingDialogEffect(
  requests: Flow<Unit>,
  onAsked: () -> Unit,
) {
  val review = rememberRatingDialog() ?: return
  val lifecycle = LocalLifecycleOwner.current.lifecycle
  val asked by rememberUpdatedState(onAsked)
  LaunchedEffect(review, lifecycle, requests) {
    // Started, not resumed: Play shows its dialog in an activity of its own, which pauses this one.
    lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
      requests.collect { if (review.ask()) asked() }
    }
  }
}
