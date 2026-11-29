package com.pocketvcr.core.ktx

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

/**
 * Runs at most [limit] of [transform] at once and keeps the order of the elements. A failure of one cancels
 * the rest and is thrown on.
 */
internal suspend fun <T, R> Iterable<T>.mapConcurrently(
  limit: Int,
  transform: suspend (T) -> R,
): List<R> {
  val permits = Semaphore(limit)
  return coroutineScope { map { element -> async { permits.withPermit { transform(element) } } }.awaitAll() }
}
