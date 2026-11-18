package com.pocketvcr.core.platform.files

import co.touchlab.kermit.Logger
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.di.IoDispatcher
import com.pocketvcr.core.domain.tape.VideoRef
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import io.github.vinceglb.filekit.PlatformFile
import io.github.vinceglb.filekit.path
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import okio.FileSystem
import okio.IOException
import okio.Path
import okio.Path.Companion.toPath
import okio.use
import kotlin.time.Instant

private const val ExportExtension = ".mp4"
private const val FallbackName = "tape"
private const val LongestName = 100

private val Log = Logger.withTag("ExportFiles")

@ContributesBinding(AppScope::class)
@Inject
internal class StoredExportFiles(
  private val directories: Directories,
  @IoDispatcher private val io: CoroutineDispatcher,
) : ExportFiles {
  private val folder by lazy { ExportFolder(exportsDirectory().path.toPath(), directories, io) }

  override fun newOutput(name: String): VideoRef = folder.newOutput(name)

  override suspend fun date(
    output: VideoRef,
    at: Instant,
  ) = folder.date(output, at)

  override suspend fun delete(output: VideoRef) = folder.delete(output)

  override suspend fun size(output: VideoRef): Long? = folder.size(output)

  override suspend fun sweep() = folder.sweep()
}

internal class ExportFolder(
  private val directory: Path,
  private val directories: Directories,
  private val io: CoroutineDispatcher,
) : ExportFiles {
  private val files = FileSystem.SYSTEM

  override fun newOutput(name: String): VideoRef {
    directories.ensure(PlatformFile(directory.toString()))
    val file = directory / (safeFileName(name) + ExportExtension)
    files.delete(file)
    return VideoRef.File(file.toString())
  }

  override suspend fun date(
    output: VideoRef,
    at: Instant,
  ) {
    val path = (output as? VideoRef.File)?.path ?: return
    try {
      val dated = withContext(io) { files.openReadWrite(path.toPath(), mustExist = true).use { it.stampMp4Dates(at) } }
      if (!dated) Log.w { "No header to date in ${path.toPath().name}" }
    } catch (cancelled: CancellationException) {
      throw cancelled
    } catch (failure: Exception) {
      Log.w(failure) { "Could not date ${path.toPath().name}" }
    }
  }

  override suspend fun delete(output: VideoRef) {
    val path = (output as? VideoRef.File)?.path ?: return
    withContext(io) { files.delete(path.toPath()) }
  }

  override suspend fun size(output: VideoRef): Long? {
    val path = (output as? VideoRef.File)?.path ?: return null
    return withContext(io) {
      try {
        files.metadataOrNull(path.toPath())?.size
      } catch (_: IOException) {
        null
      }
    }
  }

  override suspend fun sweep() {
    withContext(io) {
      files.listOrNull(directory)?.forEach { files.deleteRecursively(it) }
    }
  }
}

/** [name] with whatever a file name cannot hold replaced, never blank and never starting with a dot. */
internal fun safeFileName(name: String): String {
  val safe =
    name
      .map { if (it.isLetterOrDigit() || it in " -_.") it else '_' }
      .joinToString("")
      .trim()
      .trimStart('.')
      .take(LongestName)
      .trim()
  return safe.ifEmpty { FallbackName }
}
