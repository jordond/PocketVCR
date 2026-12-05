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

// The Rental's clunk, whatever sound set the deck plays, so a copy sounds the same to whoever receives it.
private const val ClunkFile = "files/sounds/play_engage.wav"

/**
 * Holds the bundled files a copy's leader is laid from: [bars] where the format's leader shows colour bars, and
 * [clunk] where it opens on the deck's PLAY clunk.
 */
internal class LeaderMedia(
  val bars: ByteArray? = null,
  val clunk: ByteArray? = null,
)

/**
 * Reads the colour bars once. Null when they cannot be read, and then a copy that needs them is not made.
 */
internal fun interface LeaderBars {
  suspend fun bytes(): ByteArray?
}

/**
 * Reads the PLAY clunk once. Null when it cannot be read, and then a copy that needs it is not made.
 */
internal fun interface LeaderClunk {
  suspend fun bytes(): ByteArray?
}

/**
 * Reads [file] from the app's resources on first use and keeps it.
 */
private class BundledFile(
  private val file: String,
) {
  private val reading = Mutex()
  private var read: ByteArray? = null

  @OptIn(ExperimentalResourceApi::class)
  suspend fun bytes(): ByteArray? =
    reading.withLock {
      read ?: nullOnFailure(Log, "$file could not be read") { Res.readBytes(file).also { read = it } }
    }
}

@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
@Inject
internal class ResourceLeaderBars : LeaderBars {
  private val file = BundledFile(BarsFile)

  override suspend fun bytes(): ByteArray? = file.bytes()
}

@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
@Inject
internal class ResourceLeaderClunk : LeaderClunk {
  private val file = BundledFile(ClunkFile)

  override suspend fun bytes(): ByteArray? = file.bytes()
}

/**
 * Reads the files a copy's leader is laid from, only those [look]'s format needs.
 */
@Inject
internal class LeaderFiles(
  private val bars: LeaderBars,
  private val clunk: LeaderClunk,
) {
  /**
   * Null when a file [look]'s leader needs cannot be read.
   */
  suspend fun mediaFor(look: VhsLook): LeaderMedia? {
    val leader = TapeLeader.of(look.format)
    val barsBytes = if (leader.bars) bars.bytes() ?: return null else null
    val clunkBytes = if (leader.clunk) clunk.bytes() ?: return null else null
    return LeaderMedia(barsBytes, clunkBytes)
  }
}
