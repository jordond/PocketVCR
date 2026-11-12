package app.bekindrewind.core.platform.files

import app.bekindrewind.core.di.AppScope
import app.bekindrewind.core.domain.tape.VideoRef
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject

/**
 * An export on web is built in memory and held as an object URL, which the exporter makes when it
 * is done. So [newOutput] returns an empty [VideoRef.Uri] as a placeholder for it to replace.
 */
@ContributesBinding(AppScope::class)
@Inject
internal class ObjectUrlExportFiles : ExportFiles {
  override fun newOutput(name: String): VideoRef = VideoRef.Uri("")

  override suspend fun delete(output: VideoRef) {
    val url = (output as? VideoRef.Uri)?.uri?.takeIf(String::isNotEmpty) ?: return
    revokeObjectUrl(url)
  }

  override suspend fun sweep() = Unit
}

@Suppress("UNUSED_PARAMETER")
private fun revokeObjectUrl(url: String): Unit = js("URL.revokeObjectURL(url)")
