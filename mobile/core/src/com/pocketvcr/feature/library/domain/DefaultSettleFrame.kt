package com.pocketvcr.feature.library.domain

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.tape.SettleFrame
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.TapePart
import com.pocketvcr.core.domain.tape.TapeRepository
import com.pocketvcr.core.domain.tape.frameOf
import com.pocketvcr.core.platform.files.VideoDownloads
import com.pocketvcr.core.platform.media.ProbeOutcome
import com.pocketvcr.core.platform.media.VideoProber
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.first

@ContributesBinding(AppScope::class)
@Inject
internal class DefaultSettleFrame(
  private val repository: TapeRepository,
  private val prober: VideoProber,
  private val downloads: VideoDownloads,
) : SettleFrame {
  override suspend fun invoke(tape: Tape): Tape {
    if (!tape.frameProvisional) return tape
    val first = tape.parts.first()
    val size = (first.displaySize ?: measured(first))?.takeIf { frameOf(it) != null } ?: return tape
    repository.setDisplaySize(first.id, size)
    return repository.tape(tape.id).first() ?: tape
  }

  /** A video that is not on the device is not fetched for its shape: what the platform says of it is taken. */
  private suspend fun measured(part: TapePart): IntSize? {
    val pending = downloads.pending(part.video)
    if (pending != null) return pending.displaySize
    return (prober.probe(part.video) as? ProbeOutcome.Playable)?.info?.displaySize
  }
}
