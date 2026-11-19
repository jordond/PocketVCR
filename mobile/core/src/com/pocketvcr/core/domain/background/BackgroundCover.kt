package com.pocketvcr.core.domain.background

/** Who asked for the work to stop: the user, or the system, which is not the user's choice and must not undo anything. */
enum class StoppedBy {
  User,
  System,
}

/** What the platform tells the user is going on, so that its text says the right thing. */
enum class BackgroundJob {
  Export,
  Prepare,
}

/** Which video of [of] a batch is being worked on, counting from 1. */
data class CoverStep(
  val index: Int,
  val of: Int,
)

/** One piece of work's hold on the platform's cover. Only the one the cover is showing moves it. */
interface BackgroundCover {
  fun progress(fraction: Float)

  /** Tells which video of a batch is being worked on. Nothing is said for a batch of one. */
  fun step(step: CoverStep)

  /** The work ended, however it ended. A second call does nothing. */
  fun end()
}

/** For work whose caller holds the real cover. */
object NoBackgroundCover : BackgroundCover {
  override fun progress(fraction: Float) = Unit

  override fun step(step: CoverStep) = Unit

  override fun end() = Unit
}
