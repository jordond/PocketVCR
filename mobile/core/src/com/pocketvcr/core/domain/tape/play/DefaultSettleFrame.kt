package com.pocketvcr.core.domain.tape.play

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.data.tape.TapeRepository
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.TapePart
import com.pocketvcr.core.model.tape.frameOf
import com.pocketvcr.core.platform.media.VideoProber
import com.pocketvcr.core.platform.media.infoOrNull
import com.pocketvcr.core.platform.video.VideoDownloads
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

  // A video not on the device is not fetched for its shape: what the platform says of it is taken.
  private suspend fun measured(part: TapePart): IntSize? {
    val pending = downloads.pending(part.video)
    if (pending != null) return pending.displaySize
    return prober.infoOrNull(part.video)?.displaySize
  }
}
