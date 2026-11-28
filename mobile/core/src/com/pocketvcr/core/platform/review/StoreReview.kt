package com.pocketvcr.core.platform.review

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.flow.Flow

/** The store's own rating dialog. */
internal interface StoreReview {
  /** True once the store was asked. Whether its dialog showed is never known. */
  suspend fun ask(): Boolean
}

/** Null on desktop and web, which have no store dialog. */
@Composable
internal expect fun rememberStoreReview(): StoreReview?

/**
 * Asks the store for its rating dialog on each of [requests], and calls [onAsked] once it was
 * asked. It collects only while the app is in front, so a request made in the background is
 * dropped, and leaving the front cancels an ask under way.
 */
@Composable
fun StoreReviewEffect(
  requests: Flow<Unit>,
  onAsked: () -> Unit,
) {
  val review = rememberStoreReview() ?: return
  val lifecycle = LocalLifecycleOwner.current.lifecycle
  val asked by rememberUpdatedState(onAsked)
  LaunchedEffect(review, lifecycle, requests) {
    // Started, not resumed: Play shows its dialog in an activity of its own, which pauses this one.
    lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
      requests.collect { if (review.ask()) asked() }
    }
  }
}
