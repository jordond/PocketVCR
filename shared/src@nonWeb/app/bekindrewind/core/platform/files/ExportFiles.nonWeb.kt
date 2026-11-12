package app.bekindrewind.core.platform.files

import app.bekindrewind.core.di.AppScope
import app.bekindrewind.core.domain.tape.VideoRef
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import io.github.vinceglb.filekit.path
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toPath

private const val ExportExtension = ".mp4"
private const val FallbackName = "tape"
private const val LongestName = 100

@ContributesBinding(AppScope::class)
@Inject
internal class StoredExportFiles : ExportFiles {
  private val folder by lazy { ExportFolder(exportsDirectory().path.toPath()) }

  override fun newOutput(name: String): VideoRef = folder.newOutput(name)

  override suspend fun delete(output: VideoRef) = folder.delete(output)

  override suspend fun sweep() = folder.sweep()
}

internal class ExportFolder(
  private val directory: Path,
) : ExportFiles {
  private val files = FileSystem.SYSTEM

  override fun newOutput(name: String): VideoRef {
    files.createDirectories(directory)
    val file = directory / (safeFileName(name) + ExportExtension)
    files.delete(file)
    return VideoRef.File(file.toString())
  }

  override suspend fun delete(output: VideoRef) {
    val path = (output as? VideoRef.File)?.path ?: return
    withContext(Dispatchers.IO) { files.delete(path.toPath()) }
  }

  override suspend fun sweep() {
    withContext(Dispatchers.IO) {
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
