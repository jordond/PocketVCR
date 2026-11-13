package app.bekindrewind.core.platform.media

import app.bekindrewind.core.di.AppScope
import app.bekindrewind.core.domain.tape.TapeId
import app.bekindrewind.core.domain.tape.VideoInfo
import app.bekindrewind.core.domain.tape.VideoRef
import app.bekindrewind.core.platform.files.copiesDirectory
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import io.github.vinceglb.filekit.PlatformFile
import io.github.vinceglb.filekit.createDirectories
import io.github.vinceglb.filekit.delete
import io.github.vinceglb.filekit.exists
import io.github.vinceglb.filekit.list
import io.github.vinceglb.filekit.name
import io.github.vinceglb.filekit.path
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext

private const val CopyExtension = ".mp4"

@ContributesBinding(AppScope::class)
@Inject
internal class StoredTapeCopies(
  private val exporter: TapeExporter,
) : TapeCopies {
  override suspend fun find(tape: TapeId): VideoRef? =
    withContext(Dispatchers.IO) { fileOf(tape).takeIf { it.exists() }?.let { VideoRef.File(it.path) } }

  override fun make(
    tape: TapeId,
    video: VideoRef,
    info: VideoInfo,
  ): Flow<ExportProgress> =
    flow {
      val file = withContext(Dispatchers.IO) { fileOf(tape).also { copiesDirectory().createDirectories() } }
      var finished = false
      try {
        exporter.copy(video, info.copyHeightPx, VideoRef.File(file.path)).collect { progress ->
          if (progress is ExportProgress.Finished) finished = true
          emit(progress)
        }
      } finally {
        if (!finished) withContext(NonCancellable) { delete(tape) }
      }
    }

  override suspend fun delete(tape: TapeId) {
    withContext(Dispatchers.IO) {
      val file = fileOf(tape)
      if (file.exists()) file.delete()
    }
  }

  override suspend fun deleteAllExcept(tapes: Set<TapeId>) {
    val names = tapes.map { it.value + CopyExtension }.toSet()
    withContext(Dispatchers.IO) {
      val directory = copiesDirectory()
      if (directory.exists()) directory.list().filter { it.name !in names }.forEach { it.delete() }
    }
  }

  private fun fileOf(tape: TapeId): PlatformFile = PlatformFile(copiesDirectory(), tape.value + CopyExtension)
}
