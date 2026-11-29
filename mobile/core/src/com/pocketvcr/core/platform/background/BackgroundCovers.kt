package com.pocketvcr.core.platform.background

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.model.background.BackgroundJob
import com.pocketvcr.core.model.background.CoverStep
import com.pocketvcr.core.model.background.StoppedBy
import com.pocketvcr.core.platform.sync.ThreadLock
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineScope

/**
 * Lets work carry on when the app goes to the background. Each call may come from any thread and none
 * throws. The platform shows one cover at a time: the latest [begin], and the one before it once that ends.
 */
internal interface BackgroundCovers {
  /**
   * [cancel] says who asked and may be called from any thread. [name] is only for an export.
   */
  fun begin(
    name: String,
    cancel: (StoppedBy) -> Unit,
    job: BackgroundJob = BackgroundJob.Export,
  ): BackgroundCover
}

internal interface PlatformCover {
  fun begin(
    name: String,
    job: BackgroundJob,
    cancel: (StoppedBy) -> Unit,
  )

  /**
   * Shows other work in the attached cover without asking for a new one: iOS accepts a request only from
   * the foreground, and a new Android worker would restart the notification. With none attached it
   * does what [begin] does.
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

internal object NoPlatformCover : PlatformCover {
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
 * Keeps an export and a copy from ending each other's cover. Each [begin] pushes a [Cover], one below the
 * top only keeps its place, and ending the top shows the next. A stack change and its [platform] call are
 * one step under a lock, so an end and a begin from two threads cannot cross.
 */
internal class DefaultBackgroundCovers(
  private val platform: PlatformCover,
) : BackgroundCovers {
  private val lock = ThreadLock()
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
      platform.begin(name, job, cancel)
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
        if (covers.lastOrNull() === this) platform.retarget(name, job, cancel, fraction, step)
      }

    override fun progress(fraction: Float) =
      locked {
        this.fraction = fraction
        if (covers.lastOrNull() === this) platform.progress(fraction)
      }

    override fun end() =
      locked {
        if (this !in covers) return@locked
        val wasTop = covers.last() === this
        covers = covers - this
        if (!wasTop) return@locked
        val next = covers.lastOrNull()
        if (next ==
          null
        ) {
          platform.end()
        } else {
          platform.retarget(next.name, next.job, next.cancel, next.fraction, next.step)
        }
      }
  }
}

internal expect fun platformCover(scope: CoroutineScope): PlatformCover

@BindingContainer
@ContributesTo(AppScope::class)
internal object BackgroundCoversBindings {
  @Provides
  @SingleIn(AppScope::class)
  fun provideBackgroundCovers(scope: CoroutineScope): BackgroundCovers = DefaultBackgroundCovers(platformCover(scope))
}
