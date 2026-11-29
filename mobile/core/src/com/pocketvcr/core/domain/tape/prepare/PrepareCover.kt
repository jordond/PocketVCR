package com.pocketvcr.core.domain.tape.prepare

import com.pocketvcr.core.model.background.BackgroundJob
import com.pocketvcr.core.model.background.CoverStep
import com.pocketvcr.core.model.background.StoppedBy
import com.pocketvcr.core.model.tape.prepare.fraction
import com.pocketvcr.core.platform.background.BackgroundCover
import com.pocketvcr.core.platform.background.BackgroundCovers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal class CoverCount(
  val done: Int,
  val total: Int,
)

/**
 * Holds one background cover for the whole queue: begun at the first real work, showing the count across the batches,
 * and ended when no batch is left working under it. A copy made under its asker's own cover never comes here.
 */
internal class PrepareCover(
  private val covers: BackgroundCovers,
  private val cancel: (StoppedBy) -> Unit,
) {
  private val lock = Mutex()
  private var cover: BackgroundCover? = null
  private var working = 0
  private var lastStep: CoverStep? = null

  suspend fun enter() = lock.withLock { working++ }

  /**
   * Reads [count] under the cover's lock, so two batches cannot show their steps out of order.
   */
  suspend fun report(
    fraction: Float?,
    count: () -> CoverCount,
  ) = lock.withLock {
    val counted = count()
    val held = cover ?: covers.begin("", cancel = cancel, BackgroundJob.Prepare).also { cover = it }
    val total = counted.total.coerceAtLeast(1)
    val step = CoverStep((counted.done + 1).coerceAtMost(total), total)
    if (step != lastStep) {
      lastStep = step
      held.step(step)
    }
    fraction?.takeIf { it.isFinite() }?.let { held.progress(((counted.done + it) / total).coerceIn(0f, 1f)) }
  }

  suspend fun leave() {
    withContext(NonCancellable) {
      lock.withLock {
        if (--working == 0) {
          cover?.end()
          cover = null
          lastStep = null
        }
      }
    }
  }
}
