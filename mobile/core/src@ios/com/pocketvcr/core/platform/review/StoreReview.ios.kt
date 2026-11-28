package com.pocketvcr.core.platform.review

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.flow.Flow
import platform.StoreKit.SKStoreReviewController
import platform.UIKit.UIApplication
import platform.UIKit.UISceneActivationStateForegroundActive
import platform.UIKit.UIWindowScene

@Composable
actual fun StoreReviewEffect(requests: Flow<Unit>) {
  LaunchedEffect(requests) {
    requests.collect {
      UIApplication.sharedApplication.connectedScenes
        .filterIsInstance<UIWindowScene>()
        .firstOrNull { it.activationState == UISceneActivationStateForegroundActive }
        ?.let(SKStoreReviewController::requestReviewInScene)
    }
  }
}
