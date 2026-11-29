package com.pocketvcr.core.platform.appicon

import kotlinx.coroutines.CoroutineDispatcher

internal actual fun platformAppIconSwitcher(
  io: CoroutineDispatcher,
  main: CoroutineDispatcher,
): AppIconSwitcher = NoAppIconSwitcher
