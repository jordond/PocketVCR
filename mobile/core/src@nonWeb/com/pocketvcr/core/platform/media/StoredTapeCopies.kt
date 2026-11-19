package com.pocketvcr.core.platform.media

import co.touchlab.kermit.Logger
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.di.IoDispatcher
import com.pocketvcr.core.domain.media.MediaError
import com.pocketvcr.core.domain.tape.VideoIdentity
import com.pocketvcr.core.domain.tape.VideoInfo
import com.pocketvcr.core.domain.tape.VideoKey
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.platform.files.Directories
import com.pocketvcr.core.platform.files.VideoSourceStamp
import com.pocketvcr.core.platform.files.copiesDirectory
import com.pocketvcr.core.platform.files.fileName
import com.pocketvcr.core.platform.files.sweep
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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

private val Log = Logger.withTag("StoredTapeCopies")

private const val CopyExtension = ".mp4"
private const val AsideMark = ".part"
private const val KeyLength = 16
private const val FnvOffset = -3750763034362895579L
private const val FnvPrime = 1099511628211L

/**
 * A whole copy's file name is its video's key and its stamp: `<key>-<stamp>.mp4`. A key can hold a path,
 * which a file name cannot, so it is written as 16 hex digits of a 64-bit FNV-1a hash of it.
 */
internal fun copyFileName(
  key: VideoKey,
  stamp: String,
): String = "${keyPrefix(key)}-$stamp$CopyExtension"

/**
 * The name a copy is written under until it is whole: `<key>-<stamp>.part.mp4`. It ends in the
 * copy's own extension because filmstrip reads a file back once it has written it, and
 * AVFoundation opens a file by what its name ends in: under `.mp4.part` every copy on iOS was
 * written whole and then refused as unreadable.
 */
internal fun asideFileName(copy: String): String = copy.removeSuffix(CopyExtension) + AsideMark + CopyExtension

internal enum class CopyFileKind { Whole, Aside }

/**
 * What the file called [name] in the copies directory is. Null for anything else, which no copy
 * is read from and a sweep takes: that includes `<key>-<stamp>.mp4.part`, the name a copy was
 * written under before [asideFileName].
 */
internal fun copyFileKind(name: String): CopyFileKind? =
  when {
    name.length <= KeyLength || name[KeyLength] != '-' || !name.endsWith(CopyExtension) -> null
    name.endsWith(AsideMark + CopyExtension) -> CopyFileKind.Aside
    else -> CopyFileKind.Whole
  }

internal fun keyPrefix(key: VideoKey): String {
  var hash = FnvOffset
  for (byte in key.value.encodeToByteArray()) hash = (hash xor (byte.toLong() and 0xff)) * FnvPrime
  return hash.toULong().toString(radix = 16).padStart(KeyLength, '0')
}

internal class StoredTapeCopies(
  private val exporter: TapeExporter,
  private val identity: VideoIdentity,
  private val sources: VideoSourceStamp,
  private val io: CoroutineDispatcher,
  private val directories: Directories,
  private val directory: () -> PlatformFile,
) : TapeCopies {
  private val guard = Mutex()
  private val turns = mutableMapOf<String, Turn>()

  /** Who is making or waiting to make one video's copy. It is dropped when nobody is. */
  private class Turn {
    val mutex = Mutex()
    var users = 0
  }

  override suspend fun find(
    video: VideoRef,
    info: VideoInfo,
  ): VideoRef? {
    val name = fileName(video, info) ?: return null
    return withContext(io) { PlatformFile(directory(), name).takeIf { it.exists() }?.let { VideoRef.File(it.path) } }
  }

  override fun make(
    video: VideoRef,
    info: VideoInfo,
  ): Flow<ExportProgress> =
    flow {
      val prefix = keyPrefix(identity.key(video))
      val turn = enter(prefix)
      try {
        if (!turn.mutex.tryLock()) {
          emit(ExportProgress.Waiting)
          turn.mutex.lock()
        }
        try {
          val name = fileName(video, info)
          val whole = name?.let { withContext(io) { PlatformFile(directory(), it).takeIf { file -> file.exists() } } }
          when {
            name == null -> emit(ExportProgress.Failed(MediaError.Unreadable))
            whole != null -> emit(ExportProgress.Finished(VideoRef.File(whole.path)))
            else -> write(video, info, name, prefix)
          }
        } finally {
          turn.mutex.unlock()
        }
      } finally {
        withContext(NonCancellable) { leave(prefix) }
      }
    }

  private suspend fun FlowCollector<ExportProgress>.write(
    video: VideoRef,
    info: VideoInfo,
    name: String,
    prefix: String,
  ) {
    val (whole, aside) =
      orFailed("make room for the copy") {
        withContext(io) {
          directories.ensure(directory())
          PlatformFile(directory(), name) to
            PlatformFile(directory(), asideFileName(name)).also { if (it.exists()) it.delete() }
        }
      } ?: return
    var written = false
    var placed = false
    try {
      exporter.copy(video, info.copyHeightPx, VideoRef.File(aside.path)).collect { progress ->
        if (progress is ExportProgress.Finished) written = true else emit(progress)
      }
      if (written) {
        orFailed("put the copy in place") { withContext(io) { aside.atomicMove(whole) } } ?: return
        placed = true
        withContext(io) { directory().sweep(Log) { it.startsWith("$prefix-") && it != name } }
        emit(ExportProgress.Finished(VideoRef.File(whole.path)))
      }
    } finally {
      if (!placed) withContext(NonCancellable + io) { aside.delete(mustExist = false) }
    }
  }

  /**
   * What [step] answers, or null once its failure has been emitted as [ExportProgress.Failed]: the
   * storage failing is an outcome of the copy, not something for its collector to catch.
   */
  private suspend fun <T : Any> FlowCollector<ExportProgress>.orFailed(
    what: String,
    step: suspend () -> T,
  ): T? =
    try {
      step()
    } catch (cancelled: CancellationException) {
      throw cancelled
    } catch (failure: Exception) {
      Log.e(failure) { "Could not $what" }
      emit(ExportProgress.Failed(MediaError.Unknown(failure.message ?: failure.toString())))
      null
    }

  override suspend fun holds(video: VideoRef): Boolean = storedFor(video) != null

  override suspend fun storedFor(video: VideoRef): VideoRef? {
    val prefix = keyPrefix(identity.key(video))
    val stamp = sources.of(video)
    val ending = if (stamp == null) CopyExtension else "-$stamp$CopyExtension"
    return withContext(
      io,
    ) { wholeOf(prefix).firstOrNull { it.fileName.endsWith(ending) }?.let { VideoRef.File(it.path) } }
  }

  /**
   * Holds [guard] through the sweep, so a make cannot enter between the look at who is making and
   * the delete, and have the file it has just started taken from under it.
   */
  override suspend fun delete(video: VideoRef) {
    val prefix = keyPrefix(identity.key(video))
    guard.withLock {
      val making = prefix in turns
      withContext(io) {
        directory().sweep(Log) { it.startsWith("$prefix-") && (!making || copyFileKind(it) != CopyFileKind.Aside) }
      }
    }
  }

  /** Holds [guard] through the sweep, as [delete] does. */
  override suspend fun deleteAllExcept(videos: Set<VideoKey>) {
    val kept = videos.mapTo(mutableSetOf(), ::keyPrefix)
    guard.withLock {
      withContext(io) {
        directory().sweep(Log) { name ->
          val prefix = name.take(KeyLength)
          prefix !in turns && (prefix !in kept || copyFileKind(name) != CopyFileKind.Whole)
        }
      }
    }
  }

  /** Null when the platform cannot reach the video now, which is not the same as having nothing to stamp it by. */
  private suspend fun fileName(
    video: VideoRef,
    info: VideoInfo,
  ): String? = sources.of(video)?.let { copyFileName(identity.key(video), "${info.copyStamp().value}-$it") }

  private suspend fun enter(prefix: String): Turn =
    guard.withLock { turns.getOrPut(prefix) { Turn() }.also { it.users++ } }

  private suspend fun leave(prefix: String) {
    guard.withLock { if (--turns.getValue(prefix).users == 0) turns.remove(prefix) }
  }

  private fun wholeOf(prefix: String): List<PlatformFile> =
    filesOf(prefix).filter { copyFileKind(it.fileName) == CopyFileKind.Whole }

  private fun filesOf(prefix: String): List<PlatformFile> {
    val files = directory()
    return if (files.exists()) files.list().filter { it.fileName.startsWith("$prefix-") } else emptyList()
  }
}

@BindingContainer
@ContributesTo(AppScope::class)
internal object TapeCopiesModule {
  @Provides
  @SingleIn(AppScope::class)
  fun provideTapeCopies(
    exporter: TapeExporter,
    identity: VideoIdentity,
    sources: VideoSourceStamp,
    @IoDispatcher io: CoroutineDispatcher,
    directories: Directories,
  ): TapeCopies = StoredTapeCopies(exporter, identity, sources, io, directories, ::copiesDirectory)
}
