package com.pocketvcr.core.platform.media.pictures

import androidx.compose.ui.graphics.ImageBitmap
import co.touchlab.kermit.Logger
import co.touchlab.kermit.Severity
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.di.IoDispatcher
import com.pocketvcr.core.ktx.nullOnFailure
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.TapePart
import com.pocketvcr.core.platform.media.VideoProber
import com.pocketvcr.core.platform.media.copies.TapeCopies
import com.pocketvcr.core.platform.media.copies.readable
import com.pocketvcr.core.platform.media.filmstrip.VideoSourceResolver
import com.pocketvcr.core.platform.media.filmstrip.turnedClip
import com.pocketvcr.core.platform.media.infoOrNull
import com.pocketvcr.core.platform.storage.StorageDirectories
import com.pocketvcr.core.platform.storage.fileName
import com.pocketvcr.core.platform.storage.labelsDirectory
import com.pocketvcr.core.platform.video.VideoAccess
import dev.jordond.filmstrip.media.MediaSink
import dev.jordond.filmstrip.still.FrameRenderer
import dev.jordond.filmstrip.still.StillResult
import dev.jordond.filmstrip.still.StillSpec
import dev.jordond.filmstrip.still.still
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import io.github.vinceglb.filekit.PlatformFile
import io.github.vinceglb.filekit.atomicMove
import io.github.vinceglb.filekit.delete
import io.github.vinceglb.filekit.exists
import io.github.vinceglb.filekit.list
import io.github.vinceglb.filekit.path
import io.github.vinceglb.filekit.readBytes
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.decodeToImageBitmap

private val Log = Logger.withTag("DefaultLabelPictures")

internal class DefaultLabelPictures(
  private val frames: FrameRenderer,
  private val sources: VideoSourceResolver,
  private val prober: VideoProber,
  private val copies: TapeCopies,
  private val access: VideoAccess,
  private val directories: StorageDirectories,
  private val io: CoroutineDispatcher,
  private val directory: () -> PlatformFile,
) : LabelPictures {
  private val files =
    LabelFiles(
      exists = { fileNamed(it).exists() },
      delete = { fileNamed(it).delete(mustExist = false) },
      move = { from, to -> fileNamed(from).atomicMove(fileNamed(to)) },
      list = { directory().let { if (it.exists()) it.list().map { file -> file.fileName } else emptyList() } },
    )

  // Makes, deletes and sweeps one at a time, so the only aside file a sweep finds is one no make will finish.
  private val writing = Mutex()

  override suspend fun stored(tape: TapeId): ImageBitmap? =
    nullOnFailure(Log, "Could not read the label picture of ${tape.value}", Severity.Error) {
      withContext(io) {
        val file = fileNamed(files.nameOf(tape))
        if (file.exists()) file.readBytes().decodeToImageBitmap() else null
      }
    }

  override suspend fun make(
    tape: TapeId,
    part: TapePart,
  ): ImageBitmap? =
    withContext(io) {
      writing.withLock {
        // A part whose video is gone and whose copy is held takes its picture from the copy.
        val readable = copies.readable(part.video, access)
        val source = sources.resolve(readable) ?: return@withLock null
        val video = prober.infoOrNull(readable) ?: return@withLock null
        val placed =
          files.replace(tape) { aside ->
            directories.ensure(directory())
            val spec = StillSpec(heightPx = labelHeightPx(part.turn.of(video.displaySize)))
            val clip = turnedClip(source, part.turn)
            frames.still(clip, part.labelMoment, MediaSink.ofPath(fileNamed(aside).path), spec) is StillResult.Success
          }
        if (placed) stored(tape) else null
      }
    }

  override suspend fun delete(tape: TapeId) {
    withContext(io) {
      writing.withLock {
        val name = files.nameOf(tape)
        fileNamed(name).delete(mustExist = false)
      }
    }
  }

  override suspend fun setAside(tape: TapeId) = withContext(io) { writing.withLock { files.keep(tape) } }

  override suspend fun putBack(tape: TapeId) = withContext(io) { writing.withLock { files.putBack(tape) } }

  override suspend fun dropAside(tape: TapeId) = withContext(io) { writing.withLock { files.dropKept(tape) } }

  override suspend fun deleteAllExcept(tapes: Set<TapeId>) {
    withContext(io) { writing.withLock { files.sweep(tapes) } }
  }

  private fun fileNamed(name: String): PlatformFile = PlatformFile(directory(), name)
}

@BindingContainer
@ContributesTo(AppScope::class)
internal object LabelPicturesBindings {
  @Provides
  @SingleIn(AppScope::class)
  fun provideLabelPictures(
    frames: FrameRenderer,
    sources: VideoSourceResolver,
    prober: VideoProber,
    copies: TapeCopies,
    access: VideoAccess,
    directories: StorageDirectories,
    @IoDispatcher io: CoroutineDispatcher,
  ): LabelPictures = DefaultLabelPictures(frames, sources, prober, copies, access, directories, io, ::labelsDirectory)
}
