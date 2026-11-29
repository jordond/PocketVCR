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
import com.pocketvcr.core.platform.app.activity

private val Log = Logger.withTag("RatingDialog")

@Composable
internal actual fun rememberRatingDialog(): RatingDialog? {
  val activity = LocalContext.current.activity ?: return null
  return remember(activity) { PlayRatingDialog(activity) }
}

// Bound to one activity: a turn or a fold makes a new one, and the effect's cancellation drops an ask.
private class PlayRatingDialog(
  private val activity: Activity,
) : RatingDialog {
  private val manager = ReviewManagerFactory.create(activity)

  override suspend fun ask(): Boolean =
    nullOnFailure(Log, "The review flow could not be shown") {
      manager.launchReview(activity, manager.requestReview())
      true
    } ?: false
}
