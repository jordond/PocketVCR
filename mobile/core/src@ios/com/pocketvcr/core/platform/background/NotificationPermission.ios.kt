package com.pocketvcr.core.platform.background

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState

@Composable
internal actual fun rememberNotificationPermission(onDone: () -> Unit): NotificationPermission {
  val done by rememberUpdatedState(onDone)
  return remember { NotificationPermission(shouldExplain = { false }, ask = { done() }, skip = { done() }) }
}
