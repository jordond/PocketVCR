package com.pocketvcr.core.platform.review

import android.app.Activity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import co.touchlab.kermit.Logger
import com.google.android.play.core.ktx.launchReview
import com.google.android.play.core.ktx.requestReview
import com.google.android.play.core.review.ReviewManagerFactory
import com.pocketvcr.core.ktx.nullOnFailure
import com.pocketvcr.core.platform.display.activity

private val Log = Logger.withTag("StoreReview")

@Composable
internal actual fun rememberStoreReview(): StoreReview? {
  val activity = LocalContext.current.activity ?: return null
  return remember(activity) { PlayStoreReview(activity) }
}

/** Bound to one activity: a new one (a turn or a fold) makes a new one of these, and the effect's cancellation drops an ask. */
private class PlayStoreReview(
  private val activity: Activity,
) : StoreReview {
  private val manager = ReviewManagerFactory.create(activity)

  override suspend fun ask(): Boolean =
    nullOnFailure(Log, "The review flow could not be shown") {
      manager.launchReview(activity, manager.requestReview())
      true
    } ?: false
}
