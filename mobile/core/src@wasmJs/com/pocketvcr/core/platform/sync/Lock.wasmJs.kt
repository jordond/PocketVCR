package com.pocketvcr.core.platform.sync

internal actual class Lock {
  actual fun <T> withLock(block: () -> T): T = block()
}
