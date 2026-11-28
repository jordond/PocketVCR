package com.pocketvcr.core.platform.review

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import co.touchlab.kermit.Logger
import com.google.android.play.core.review.ReviewManagerFactory
import com.pocketvcr.core.platform.display.activity
import kotlinx.coroutines.flow.Flow

private val Log = Logger.withTag("StoreReview")

@Composable
actual fun StoreReviewEffect(requests: Flow<Unit>) {
  val activity = LocalContext.current.activity ?: return
  LaunchedEffect(activity, requests) {
    val manager = ReviewManagerFactory.create(activity)
    requests.collect {
      manager
        .requestReviewFlow()
        .addOnSuccessListener { info -> manager.launchReviewFlow(activity, info) }
        .addOnFailureListener { failure -> Log.w(failure) { "The review flow could not be requested" } }
    }
  }
}
