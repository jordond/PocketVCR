package com.pocketvcr.core.platform.storage

import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

/**
 * Writes a file aside and moves it into place once whole, so a failed write leaves what was there.
 * [write] and [place] answer true on success. When either answers false or throws, or the caller is
 * cancelled first, [discard] deletes the aside file under [NonCancellable], so a cancelled caller leaves
 * none behind, and what was thrown is thrown on. True when the file was put in place.
 */
internal suspend fun writeAside(
  write: suspend () -> Boolean,
  place: suspend () -> Boolean,
  discard: suspend () -> Unit,
): Boolean {
  var placed = false
  try {
    placed = write() && place()
  } finally {
    if (!placed) withContext(NonCancellable) { discard() }
  }
  return placed
}
