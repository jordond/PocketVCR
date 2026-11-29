package com.pocketvcr.core.domain.library

import com.pocketvcr.core.model.library.PagedVideos
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow

/**
 * Create one per holder.
 */
internal interface VideoPager {
  val paged: StateFlow<PagedVideos>

  fun start(scope: CoroutineScope)

  fun retry()

  fun nearEnd()

  /**
   * What the screen shows may be stale when it returns.
   */
  fun leave()

  fun resume()
}
