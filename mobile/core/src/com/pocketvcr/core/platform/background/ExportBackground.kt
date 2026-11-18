package com.pocketvcr.core.platform.background

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.platform.sync.Lock
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn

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

/**
 * What work tells the platform so that it can carry on when the app goes to the background.
 * Each call may come from any thread, and none of them throws. The platform has one cover at a
 * time, so the latest [begin] is the one shown, and when it ends the one before it is shown again.
 */
interface ExportBackground {
  /** [cancel] stops the work and says who asked, and may be called from any thread. [name] is only for an export. */
  fun begin(
    name: String,
    cancel: (StoppedBy) -> Unit,
    job: BackgroundJob = BackgroundJob.Export,
  ): BackgroundCover
}

/** For work whose caller holds the real cover. */
object NoBackgroundCover : BackgroundCover {
  override fun progress(fraction: Float) = Unit

  override fun step(step: CoverStep) = Unit

  override fun end() = Unit
}

/** The platform's single cover, which [OwnedExportBackground] shares out. */
internal interface RawExportBackground {
  fun begin(
    name: String,
    job: BackgroundJob,
    cancel: (StoppedBy) -> Unit,
  )

  /**
   * Shows other work in the cover that is attached now, without asking for a new one: iOS accepts a
   * request only from the foreground, and a new Android worker would restart the notification.
   * Where nothing is attached it does what [begin] does.
   */
  fun retarget(
    name: String,
    job: BackgroundJob,
    cancel: (StoppedBy) -> Unit,
    fraction: Float,
    step: CoverStep?,
  )

  fun progress(fraction: Float)

  fun end()
}

internal object NoExportBackground : RawExportBackground {
  override fun begin(
    name: String,
    job: BackgroundJob,
    cancel: (StoppedBy) -> Unit,
  ) = Unit

  override fun retarget(
    name: String,
    job: BackgroundJob,
    cancel: (StoppedBy) -> Unit,
    fraction: Float,
    step: CoverStep?,
  ) = Unit

  override fun progress(fraction: Float) = Unit

  override fun end() = Unit
}

/**
 * An export that starts while a copy is being made, or the other way round, must not end the other's
 * cover. Each [begin] is a [Cover] in a stack, a [Cover] that is not on top only keeps its place, and
 * ending the top shows the next one again. A change to the stack and the call to [raw] it needs are
 * one step under a lock, so an end and a begin from two threads cannot cross.
 */
internal class OwnedExportBackground(
  private val raw: RawExportBackground,
) : ExportBackground {
  private val lock = Lock()
  private var covers = emptyList<Cover>()

  private fun <T> locked(block: () -> T): T = lock.withLock(block)

  override fun begin(
    name: String,
    cancel: (StoppedBy) -> Unit,
    job: BackgroundJob,
  ): BackgroundCover =
    locked {
      val cover = Cover(name, job, cancel)
      covers = covers + cover
      raw.begin(name, job, cancel)
      cover
    }

  private inner class Cover(
    private val name: String,
    private val job: BackgroundJob,
    private val cancel: (StoppedBy) -> Unit,
  ) : BackgroundCover {
    private var fraction = 0f
    private var step: CoverStep? = null

    override fun step(step: CoverStep) =
      locked {
        this.step = step
        if (covers.lastOrNull() === this) raw.retarget(name, job, cancel, fraction, step)
      }

    override fun progress(fraction: Float) =
      locked {
        this.fraction = fraction
        if (covers.lastOrNull() === this) raw.progress(fraction)
      }

    override fun end() =
      locked {
        if (this !in covers) return@locked
        val wasTop = covers.last() === this
        covers = covers - this
        if (!wasTop) return@locked
        val next = covers.lastOrNull()
        if (next == null) raw.end() else raw.retarget(next.name, next.job, next.cancel, next.fraction, next.step)
      }
  }
}

internal expect fun platformExportBackground(): RawExportBackground

@BindingContainer
@ContributesTo(AppScope::class)
internal object ExportBackgroundModule {
  @Provides
  @SingleIn(AppScope::class)
  fun provideExportBackground(): ExportBackground = OwnedExportBackground(platformExportBackground())
}
