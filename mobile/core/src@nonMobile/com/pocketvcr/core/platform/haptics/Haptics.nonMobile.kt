package com.pocketvcr.core.platform.haptics

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope

internal actual fun platformHaptics(
  scope: CoroutineScope,
  main: CoroutineDispatcher,
): Haptics = NoHaptics
