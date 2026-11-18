package com.pocketvcr.core.platform.media.filmstrip

import androidx.compose.ui.graphics.ImageBitmap
import co.touchlab.kermit.Logger
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.TapePart
import com.pocketvcr.core.platform.files.Directories
import com.pocketvcr.core.platform.files.fileName
import com.pocketvcr.core.platform.files.labelsDirectory
import com.pocketvcr.core.platform.media.LabelFiles
import com.pocketvcr.core.platform.media.LabelPictures
import com.pocketvcr.core.platform.media.ProbeOutcome
import com.pocketvcr.core.platform.media.VideoProber
import com.pocketvcr.core.platform.media.labelHeightPx
import com.pocketvcr.core.platform.media.labelMoment
import dev.jordond.filmstrip.media.MediaSink
import dev.jordond.filmstrip.still.FrameRenderer
import dev.jordond.filmstrip.still.StillResult
import dev.jordond.filmstrip.still.StillSpec
import dev.jordond.filmstrip.still.still
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.vinceglb.filekit.PlatformFile
import io.github.vinceglb.filekit.atomicMove
import io.github.vinceglb.filekit.delete
import io.github.vinceglb.filekit.exists
import io.github.vinceglb.filekit.list
import io.github.vinceglb.filekit.path
import io.github.vinceglb.filekit.readBytes
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.decodeToImageBitmap

private val Log = Logger.withTag("StoredLabelPictures")

@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
@Inject
internal class StoredLabelPictures(
  private val frames: FrameRenderer,
  private val sources: VideoSourceResolver,
  private val prober: VideoProber,
  private val directories: Directories,
) : LabelPictures {
  private val files =
    LabelFiles(
      exists = { fileNamed(it).exists() },
      delete = { fileNamed(it).delete(mustExist = false) },
      move = { from, to -> fileNamed(from).atomicMove(fileNamed(to)) },
      list = { labelsDirectory().let { if (it.exists()) it.list().map { file -> file.fileName } else emptyList() } },
    )

  /** Makes, deletes and sweeps one at a time, so the only file a sweep finds aside is one no make will finish. */
  private val writing = Mutex()

  override suspend fun stored(tape: TapeId): ImageBitmap? =
    try {
      withContext(Dispatchers.IO) {
        val file = fileNamed(files.nameOf(tape))
        if (file.exists()) file.readBytes().decodeToImageBitmap() else null
      }
    } catch (cancelled: CancellationException) {
      throw cancelled
    } catch (failure: Exception) {
      Log.e(failure) { "Could not read the label picture of ${tape.value}" }
      null
    }

  override suspend fun make(
    tape: TapeId,
    part: TapePart,
  ): ImageBitmap? =
    withContext(Dispatchers.IO) {
      writing.withLock {
        val source = sources.resolve(part.video) ?: return@withLock null
        val video = (prober.probe(part.video) as? ProbeOutcome.Playable)?.info ?: return@withLock null
        val placed =
          files.replace(tape) { aside ->
            directories.ensure(labelsDirectory())
            val spec = StillSpec(heightPx = labelHeightPx(video.displaySize))
            frames.still(source, part.labelMoment, MediaSink.of(fileNamed(aside).path), spec) is StillResult.Success
          }
        if (placed) stored(tape) else null
      }
    }

  override suspend fun delete(tape: TapeId) {
    withContext(Dispatchers.IO) {
      writing.withLock {
        val name = files.nameOf(tape)
        fileNamed(name).delete(mustExist = false)
      }
    }
  }

  override suspend fun deleteAllExcept(tapes: Set<TapeId>) {
    withContext(Dispatchers.IO) { writing.withLock { files.sweep(tapes) } }
  }

  private fun fileNamed(name: String): PlatformFile = PlatformFile(labelsDirectory(), name)
}
