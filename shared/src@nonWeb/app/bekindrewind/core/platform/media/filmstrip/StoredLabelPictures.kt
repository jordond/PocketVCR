package app.bekindrewind.core.platform.media.filmstrip

import androidx.compose.ui.graphics.ImageBitmap
import app.bekindrewind.core.di.AppScope
import app.bekindrewind.core.domain.tape.Tape
import app.bekindrewind.core.domain.tape.TapeId
import app.bekindrewind.core.platform.files.labelsDirectory
import app.bekindrewind.core.platform.media.LabelPictures
import app.bekindrewind.core.platform.media.ProbeOutcome
import app.bekindrewind.core.platform.media.VideoProber
import app.bekindrewind.core.platform.media.labelHeightPx
import dev.jordond.filmstrip.media.MediaSink
import dev.jordond.filmstrip.still.FrameRenderer
import dev.jordond.filmstrip.still.StillResult
import dev.jordond.filmstrip.still.StillSpec
import dev.jordond.filmstrip.still.still
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import io.github.vinceglb.filekit.PlatformFile
import io.github.vinceglb.filekit.createDirectories
import io.github.vinceglb.filekit.delete
import io.github.vinceglb.filekit.exists
import io.github.vinceglb.filekit.list
import io.github.vinceglb.filekit.name
import io.github.vinceglb.filekit.path
import io.github.vinceglb.filekit.readBytes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.decodeToImageBitmap

private const val LabelExtension = ".jpg"

/** A tenth of the way in, because the first frame of a video is often black. */
private const val LabelMomentFraction = 0.1

@ContributesBinding(AppScope::class)
@Inject
internal class StoredLabelPictures(
  private val frames: FrameRenderer,
  private val sources: VideoSourceResolver,
  private val prober: VideoProber,
) : LabelPictures {
  override suspend fun picture(tape: Tape): ImageBitmap? =
    withContext(Dispatchers.IO) {
      val file = fileOf(tape.id)
      if (!file.exists() && !make(tape, file)) return@withContext null
      runCatching { file.readBytes().decodeToImageBitmap() }.getOrNull()
    }

  override suspend fun delete(tape: TapeId) {
    withContext(Dispatchers.IO) {
      val file = fileOf(tape)
      if (file.exists()) file.delete()
    }
  }

  override suspend fun deleteAllExcept(tapes: Set<TapeId>) {
    val names = tapes.map { it.value + LabelExtension }.toSet()
    withContext(Dispatchers.IO) {
      val directory = labelsDirectory()
      if (directory.exists()) directory.list().filter { it.name !in names }.forEach { it.delete() }
    }
  }

  private suspend fun make(
    tape: Tape,
    file: PlatformFile,
  ): Boolean {
    val source = sources.resolve(tape.video) ?: return false
    val video = (prober.probe(tape.video) as? ProbeOutcome.Playable)?.info ?: return false
    labelsDirectory().createDirectories()
    val moment = tape.duration * LabelMomentFraction
    val spec = StillSpec(heightPx = labelHeightPx(video.displaySize))
    val made = frames.still(source, moment, MediaSink.of(file.path), spec) is StillResult.Success
    if (!made && file.exists()) file.delete()
    return made
  }

  private fun fileOf(tape: TapeId): PlatformFile = PlatformFile(labelsDirectory(), tape.value + LabelExtension)
}
