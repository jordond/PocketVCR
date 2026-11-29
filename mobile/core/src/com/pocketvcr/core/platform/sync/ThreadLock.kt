package com.pocketvcr.core.platform.sync

/**
 * For short work that cannot suspend, since common code has no other. None on the web.
 */
internal expect class ThreadLock() {
  fun <T> withLock(block: () -> T): T
}
