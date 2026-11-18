package com.pocketvcr.core.platform.sync

/**
 * A lock for short work that cannot suspend, since common code has no other: the platform's own
 * where there are threads, and none on the web.
 */
internal expect class Lock() {
  fun <T> withLock(block: () -> T): T
}
