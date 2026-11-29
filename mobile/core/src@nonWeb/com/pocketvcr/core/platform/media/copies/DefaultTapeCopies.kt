package com.pocketvcr.core.platform.media.copies

import co.touchlab.kermit.Logger
import co.touchlab.kermit.Severity
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.di.IoDispatcher
import com.pocketvcr.core.ktx.valueOnFailure
import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.tape.video.VideoInfo
import com.pocketvcr.core.model.tape.video.VideoKey
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.media.ExportProgress
import com.pocketvcr.core.platform.media.TapeExporter
import com.pocketvcr.core.platform.storage.StorageDirectories
import com.pocketvcr.core.platform.storage.copiesDirectory
import com.pocketvcr.core.platform.storage.fileName
import com.pocketvcr.core.platform.storage.sweep
import com.pocketvcr.core.platform.storage.writeAside
import com.pocketvcr.core.platform.video.VideoIdentity
import com.pocketvcr.core.platform.video.VideoSourceStamp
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
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

private val Log = Logger.withTag("DefaultTapeCopies")

internal class DefaultTapeCopies(
  private val exporter: TapeExporter,
  private val identity: VideoIdentity,
  private val sources: VideoSourceStamp,
  private val io: CoroutineDispatcher,
  private val directories: StorageDirectories,
  private val directory: () -> PlatformFile,
) : TapeCopies {
  private val guard = Mutex()
  private val turns = mutableMapOf<String, Turn>()

  // Dropped when nobody is making or waiting to make the copy.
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
    val placed =
      writeAside(
        write = {
          var written = false
          exporter.copy(video, info.copyHeightPx, VideoRef.File(aside.path)).collect { progress ->
            if (progress is ExportProgress.Finished) written = true else emit(progress)
          }
          written
        },
        place = { orFailed("put the copy in place") { withContext(io) { aside.atomicMove(whole) } } != null },
        discard = { withContext(io) { aside.delete(mustExist = false) } },
      )
    if (placed) {
      withContext(io) { directory().sweep(Log) { it.startsWith("$prefix-") && it != name } }
      emit(ExportProgress.Finished(VideoRef.File(whole.path)))
    }
  }

  // Emits a storage failure as [ExportProgress.Failed], an outcome of the copy, not a throw for the collector.
  private suspend fun <T : Any> FlowCollector<ExportProgress>.orFailed(
    what: String,
    step: suspend () -> T,
  ): T? =
    valueOnFailure(
      Log,
      "Could not $what",
      Severity.Error,
      onFailure = { failure ->
        emit(ExportProgress.Failed(MediaError.Unknown(failure.message ?: failure.toString())))
        null
      },
    ) { step() }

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
   * Holds [guard] through the sweep, so a make cannot start between the check and the delete and lose its file.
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

  override suspend fun deleteAllExcept(videos: Set<VideoKey>) {
    val kept = videos.mapTo(mutableSetOf(), ::keyPrefix)
    guard.withLock {
      withContext(io) {
        directory().sweep(Log) { name ->
          val prefix = name.take(CopyKeyLength)
          prefix !in turns && (prefix !in kept || copyFileKind(name) != CopyFileKind.Whole)
        }
      }
    }
  }

  // Null when the platform cannot reach the video now, which is not the same as having nothing to stamp it by.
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
internal object TapeCopiesBindings {
  @Provides
  @SingleIn(AppScope::class)
  fun provideTapeCopies(
    exporter: TapeExporter,
    identity: VideoIdentity,
    sources: VideoSourceStamp,
    @IoDispatcher io: CoroutineDispatcher,
    directories: StorageDirectories,
  ): TapeCopies = DefaultTapeCopies(exporter, identity, sources, io, directories, ::copiesDirectory)
}
