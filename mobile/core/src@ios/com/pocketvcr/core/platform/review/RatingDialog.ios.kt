package com.pocketvcr.core.platform.review

import androidx.compose.runtime.Composable
import platform.StoreKit.SKStoreReviewController
import platform.UIKit.UIApplication
import platform.UIKit.UISceneActivationStateForegroundActive
import platform.UIKit.UIWindowScene

@Composable
internal actual fun rememberRatingDialog(): RatingDialog? = AppStoreRatingDialog

private object AppStoreRatingDialog : RatingDialog {
  // Deprecated from iOS 18, but its replacement, AppStore.requestReview(in:), is Swift-only and
  // cannot be called from Kotlin.
  @Suppress("DEPRECATION")
  override suspend fun ask(): Boolean {
    val scene =
      UIApplication.sharedApplication.connectedScenes
        .filterIsInstance<UIWindowScene>()
        .firstOrNull { it.activationState == UISceneActivationStateForegroundActive }
        ?: return false
    SKStoreReviewController.requestReviewInScene(scene)
    return true
  }
}
