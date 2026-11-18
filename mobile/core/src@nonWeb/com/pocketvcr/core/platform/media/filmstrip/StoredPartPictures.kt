package com.pocketvcr.core.platform.media.filmstrip

import androidx.compose.ui.graphics.ImageBitmap
import co.touchlab.kermit.Logger
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.di.IoDispatcher
import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.core.domain.tape.TapePart
import com.pocketvcr.core.platform.files.Directories
import com.pocketvcr.core.platform.files.fileName
import com.pocketvcr.core.platform.files.sweep
import com.pocketvcr.core.platform.media.PartPictureNames
import com.pocketvcr.core.platform.media.PartPictures
import com.pocketvcr.core.platform.media.labelMoment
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
private const val PartPictureHeightPx = 120

private val Log = Logger.withTag("StoredPartPictures")

internal class StoredPartPictures(
  private val frames: FrameRenderer,
  private val sources: VideoSourceResolver,
  private val io: CoroutineDispatcher,
  private val directories: Directories,
  private val decode: (ByteArray) -> ImageBitmap,
  private val newWriter: () -> String = PartPictureNames::newWriter,
  private val directory: () -> PlatformFile,
) : PartPictures {
  private val guard = Mutex()

  /**
   * The aside names being written now. A sweep leaves these and takes every other aside file, which
   * is one the app was stopped while it wrote.
   */
  private val writing = mutableSetOf<String>()

  override suspend fun picture(part: TapePart): ImageBitmap? =
    try {
      withContext(io) { storedOrMade(part) }
    } catch (cancelled: CancellationException) {
      throw cancelled
    } catch (failure: Exception) {
      Log.e(failure) { "Could not make the picture of ${part.id.value}" }
      null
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
    val source = sources.resolve(part.video) ?: return false
    directories.ensure(directory())
    val aside = PlatformFile(directory(), PartPictureNames.asideOf(part, newWriter()))
    guard.withLock { writing += aside.fileName }
    var placed = false
    try {
      val spec = StillSpec(heightPx = PartPictureHeightPx)
      if (frames.still(source, part.labelMoment, MediaSink.of(aside.path), spec) is StillResult.Success) {
        aside.atomicMove(file)
        placed = true
      }
    } finally {
      withContext(NonCancellable) {
        if (!placed) discard(aside)
        guard.withLock { writing -= aside.fileName }
      }
    }
    return placed
  }

  /** A file that is not a whole picture must not be found as one the next time. */
  private suspend fun discard(file: PlatformFile) {
    try {
      file.delete(mustExist = false)
    } catch (cancelled: CancellationException) {
      throw cancelled
    } catch (failure: Exception) {
      Log.w(failure) { "Could not delete ${file.fileName}" }
    }
  }

  private fun fileOf(part: TapePart): PlatformFile = PlatformFile(directory(), PartPictureNames.of(part))

  /** Deletes the pictures of [part] other than the one named [except] and those being written now. */
  private suspend fun deleteOthers(
    part: PartId,
    except: String?,
  ) {
    guard.withLock { directory().sweep(Log) { PartPictureNames.isOf(it, part) && it != except && it !in writing } }
  }
}

@BindingContainer
@ContributesTo(AppScope::class)
internal object PartPicturesModule {
  /** The pictures are in the cache, which the system may empty, because a picture can be made again from its video. */
  @Provides
  @SingleIn(AppScope::class)
  fun providePartPictures(
    frames: FrameRenderer,
    sources: VideoSourceResolver,
    @IoDispatcher io: CoroutineDispatcher,
    directories: Directories,
  ): PartPictures =
    StoredPartPictures(frames, sources, io, directories, ByteArray::decodeToImageBitmap) {
      PlatformFile(FileKit.cacheDir, PartPicturesDirectory)
    }
}
