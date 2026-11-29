package com.pocketvcr.core.platform.sync

import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock as withReentrantLock

internal actual class ThreadLock {
  private val lock = ReentrantLock()

  actual fun <T> withLock(block: () -> T): T = lock.withReentrantLock(block)
}
