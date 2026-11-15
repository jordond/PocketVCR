package com.pocketvcr.core.platform.app

import kotlin.experimental.ExperimentalNativeApi

@OptIn(ExperimentalNativeApi::class)
internal actual val debugBuild: Boolean
  get() = Platform.isDebugBinary
