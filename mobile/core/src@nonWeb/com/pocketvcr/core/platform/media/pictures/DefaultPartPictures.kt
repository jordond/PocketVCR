package com.pocketvcr.core.platform.media.pictures

import androidx.compose.ui.graphics.ImageBitmap
import co.touchlab.kermit.Logger
import co.touchlab.kermit.Severity
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.di.IoDispatcher
import com.pocketvcr.core.ktx.nullOnFailure
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.TapePart
import com.pocketvcr.core.platform.media.copies.TapeCopies
import com.pocketvcr.core.platform.media.copies.readable
import com.pocketvcr.core.platform.media.filmstrip.VideoSourceResolver
import com.pocketvcr.core.platform.media.filmstrip.turnedClip
import com.pocketvcr.core.platform.storage.StorageDirectories
import com.pocketvcr.core.platform.storage.fileName
import com.pocketvcr.core.platform.storage.sweep
import com.pocketvcr.core.platform.storage.writeAside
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
import io.github.vinceglb.filekit.FileKit
import io.github.vinceglb.filekit.PlatformFile
import io.github.vinceglb.filekit.atomicMove
import io.github.vinceglb.filekit.cacheDir
import io.github.vinceglb.filekit.delete
import io.github.vinceglb.filekit.exists
import io.github.vinceglb.filekit.path
import io.github.vinceglb.filekit.readBytes
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.decodeToImageBitmap

private const val PartPicturesDirectory = "parts"

private val Log = Logger.withTag("DefaultPartPictures")

internal class DefaultPartPictures(
  private val frames: FrameRenderer,
  private val sources: VideoSourceResolver,
  private val copies: TapeCopies,
  private val access: VideoAccess,
  private val io: CoroutineDispatcher,
  private val directories: StorageDirectories,
  private val decode: (ByteArray) -> ImageBitmap,
  private val newWriter: () -> String = PartPictureNames::newWriter,
  private val directory: () -> PlatformFile,
) : PartPictures {
  private val guard = Mutex()

  // A sweep leaves these and takes every other aside file, one the app was stopped while writing.
  private val writing = mutableSetOf<String>()

  override suspend fun picture(part: TapePart): ImageBitmap? =
    nullOnFailure(Log, "Could not make the picture of ${part.id.value}", Severity.Error) {
      withContext(io) { storedOrMade(part) }
    }

  private suspend fun storedOrMade(part: TapePart): ImageBitmap? {
    val file = fileOf(part)
    if (!file.exists()) {
      if (!make(part, file)) return null
      deleteOthers(part.id, except = file.fileName)
    }
    return try {
      decode(file.readBytes())
    } catch (cancelled: CancellationException) {
      throw cancelled
    } catch (failure: Exception) {
      discard(file)
      throw failure
    }
  }

  override suspend fun delete(part: PartId) {
    withContext(io) { deleteOthers(part, except = null) }
  }

  override suspend fun deleteAllExcept(parts: Set<PartId>) {
    withContext(io) {
      guard.withLock {
        directory().sweep(Log) {
          it !in writing &&
            (PartPictureNames.partOf(it) !in parts || PartPictureNames.isAside(it))
        }
      }
    }
  }

  private suspend fun make(
    part: TapePart,
    file: PlatformFile,
  ): Boolean {
    val source = sources.resolve(copies.readable(part.video, access)) ?: return false
    directories.ensure(directory())
    val aside = PlatformFile(directory(), PartPictureNames.asideOf(part, newWriter()))
    guard.withLock { writing += aside.fileName }
    try {
      return writeAside(
        write = {
          val spec = StillSpec(heightPx = PartPictureNames.HeightPx)
          val clip = turnedClip(source, part.turn)
          when (val result = frames.still(clip, part.labelMoment, MediaSink.ofPath(aside.path), spec)) {
            is StillResult.Success -> {
              true
            }
            is StillResult.Failure -> {
              Log.w { "Could not make the picture of ${part.id.value}: ${result.error}" }
              false
            }
          }
        },
        place = {
          aside.atomicMove(file)
          true
        },
        discard = { discard(aside) },
      )
    } finally {
      withContext(NonCancellable) { guard.withLock { writing -= aside.fileName } }
    }
  }

  // A file that is not a whole picture must not be found as one next time.
  private suspend fun discard(file: PlatformFile) {
    nullOnFailure(Log, "Could not delete a part picture") { file.delete(mustExist = false) }
  }

  private fun fileOf(part: TapePart): PlatformFile = PlatformFile(directory(), PartPictureNames.of(part))

  // Spares [except] and those being written now.
  private suspend fun deleteOthers(
    part: PartId,
    except: String?,
  ) {
    guard.withLock { directory().sweep(Log) { PartPictureNames.isOf(it, part) && it != except && it !in writing } }
  }
}

@BindingContainer
@ContributesTo(AppScope::class)
internal object PartPicturesBindings {
  /**
   * In the cache, which the system may empty, since a picture can be made again from its video, or from its copy
   * once the video is gone.
   */
  @Provides
  @SingleIn(AppScope::class)
  fun providePartPictures(
    frames: FrameRenderer,
    sources: VideoSourceResolver,
    copies: TapeCopies,
    access: VideoAccess,
    @IoDispatcher io: CoroutineDispatcher,
    directories: StorageDirectories,
  ): PartPictures =
    DefaultPartPictures(frames, sources, copies, access, io, directories, ByteArray::decodeToImageBitmap) {
      PlatformFile(FileKit.cacheDir, PartPicturesDirectory)
    }
}
