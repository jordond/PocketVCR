package com.pocketvcr.core.platform.files

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.tape.VideoRef
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlin.time.Instant

/**
 * An export on web is built in memory and held as an object URL, which the exporter makes when it
 * is done. So [newOutput] returns an empty [VideoRef.Uri] as a placeholder for it to replace.
 */
@ContributesBinding(AppScope::class)
@Inject
internal class ObjectUrlExportFiles : ExportFiles {
  override fun newOutput(name: String): VideoRef = VideoRef.Uri("")

  /** A download in the browser goes into no gallery, and its name already says the tape's date. */
  override suspend fun date(
    output: VideoRef,
    at: Instant,
  ) = Unit

  override suspend fun delete(output: VideoRef) {
    val url = (output as? VideoRef.Uri)?.uri?.takeIf(String::isNotEmpty) ?: return
    revokeObjectUrl(url)
  }

  /** An object URL does not say how large its blob is. */
  override suspend fun size(output: VideoRef): Long? = null

  override suspend fun sweep() = Unit
}

@Suppress("UNUSED_PARAMETER")
private fun revokeObjectUrl(url: String): Unit = js("URL.revokeObjectURL(url)")
