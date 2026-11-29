package com.pocketvcr.core.platform.background

import com.pocketvcr.core.model.background.CoverStep

/**
 * Only the one the cover is showing moves it.
 */
internal interface BackgroundCover {
  fun progress(fraction: Float)

  /**
   * Nothing is said for a batch of one.
   */
  fun step(step: CoverStep)

  /**
   * However the work ended. A second call does nothing.
   */
  fun end()
}

/**
 * For work whose caller holds the real cover.
 */
internal object NoBackgroundCover : BackgroundCover {
  override fun progress(fraction: Float) = Unit

  override fun step(step: CoverStep) = Unit

  override fun end() = Unit
}
