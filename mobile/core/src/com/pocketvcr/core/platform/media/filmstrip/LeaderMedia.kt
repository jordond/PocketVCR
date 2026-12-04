package com.pocketvcr.core.platform.media.filmstrip

import co.touchlab.kermit.Logger
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.ktx.nullOnFailure
import com.pocketvcr.core.model.export.TapeLeader
import com.pocketvcr.core.model.look.VhsLook
import com.pocketvcr.resources.Res
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.jetbrains.compose.resources.ExperimentalResourceApi

private val Log = Logger.withTag("LeaderMedia")

private const val BarsFile = "files/leader/bars.png"

/**
 * Holds the bundled files a copy's leader is laid from: [bars] where the format's leader shows colour bars.
 */
internal class LeaderMedia(
  val bars: ByteArray? = null,
)

/**
 * Reads the colour bars once. Null when they cannot be read, and then a copy that needs them is not made.
 */
internal fun interface LeaderBars {
  suspend fun bytes(): ByteArray?
}

@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
@Inject
internal class ResourceLeaderBars : LeaderBars {
  private val reading = Mutex()
  private var read: ByteArray? = null

  @OptIn(ExperimentalResourceApi::class)
  override suspend fun bytes(): ByteArray? =
    reading.withLock {
      read ?: nullOnFailure(Log, "The leader's bars could not be read") { Res.readBytes(BarsFile).also { read = it } }
    }
}

/**
 * Gives the files [look]'s leader needs, read only where it needs them. Null when one cannot be read.
 */
internal suspend fun LeaderBars.mediaFor(look: VhsLook): LeaderMedia? {
  if (!TapeLeader.of(look.format).bars) return LeaderMedia()
  return bytes()?.let { LeaderMedia(bars = it) }
}
