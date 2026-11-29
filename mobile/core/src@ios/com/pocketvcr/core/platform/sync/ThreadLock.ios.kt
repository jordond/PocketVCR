package com.pocketvcr.core.platform.sync

import platform.Foundation.NSRecursiveLock

internal actual class ThreadLock {
  private val lock = NSRecursiveLock()

  actual fun <T> withLock(block: () -> T): T {
    lock.lock()
    try {
      return block()
    } finally {
      lock.unlock()
    }
  }
}
