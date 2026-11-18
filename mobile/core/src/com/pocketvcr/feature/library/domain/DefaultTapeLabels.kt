package com.pocketvcr.feature.library.domain

import androidx.compose.ui.graphics.ImageBitmap
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.TapeLabels
import com.pocketvcr.core.domain.tape.TapeRepository
import com.pocketvcr.core.domain.tape.asLabelSource
import com.pocketvcr.core.domain.tape.labelOutdated
import com.pocketvcr.core.platform.media.LabelPictures
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * A picture is written first and its source recorded on the tape after, so a picture that fails
 * or is cancelled leaves the old one and the old source. The work runs on the application scope,
 * and one at a time, so a screen that is left or a second tap does not stop or double it.
 */
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
@Inject
internal class DefaultTapeLabels(
  private val repository: TapeRepository,
  private val pictures: LabelPictures,
  private val appScope: CoroutineScope,
) : TapeLabels {
  private val writing = Mutex()

  override suspend fun picture(tape: Tape): ImageBitmap? {
    if (tape.labelSource != null) pictures.stored(tape.id)?.let { return it }
    return appScope.async { writing.withLock { shown(tape.id) } }.await()
  }

  /** A picture on disk that the tape has no source for, as after a stop between the two writes, is taken to be of the first video. */
  private suspend fun shown(id: TapeId): ImageBitmap? {
    val tape = repository.tape(id).first() ?: return null
    val stored = pictures.stored(id) ?: return take(tape)
    if (tape.labelSource == null) repository.setLabelSource(id, tape.parts.first().asLabelSource())
    return stored
  }

  override suspend fun update(id: TapeId): ImageBitmap? =
    appScope
      .async {
        writing.withLock {
          val tape = repository.tape(id).first() ?: return@withLock null
          if (tape.labelOutdated) take(tape) else pictures.stored(id)
        }
      }.await()

  private suspend fun take(tape: Tape): ImageBitmap? {
    val first = tape.parts.first()
    val picture = pictures.make(tape.id, first) ?: return null
    repository.setLabelSource(tape.id, first.asLabelSource())
    return picture
  }
}
