package com.pocketvcr.core.platform.sync

internal actual class ThreadLock {
  actual fun <T> withLock(block: () -> T): T = block()
}
