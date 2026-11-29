package com.pocketvcr.core.platform.export

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.model.tape.video.VideoRef
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlin.time.Instant

/**
 * The exporter builds a web export in memory as an object URL, so [newOutput] gives an empty placeholder to replace.
 */
@ContributesBinding(AppScope::class)
@Inject
internal class ObjectUrlExportFiles : ExportFiles {
  override fun newOutput(name: String): VideoRef = VideoRef.Uri("")

  /**
   * A download goes into no gallery, and its name already says the tape's date.
   */
  override suspend fun date(
    output: VideoRef,
    at: Instant,
  ) = Unit

  override suspend fun delete(output: VideoRef) {
    val url = (output as? VideoRef.Uri)?.uri?.takeIf(String::isNotEmpty) ?: return
    revokeObjectUrl(url)
  }

  /**
   * An object URL does not say how large its blob is.
   */
  override suspend fun size(output: VideoRef): Long? = null

  override suspend fun sweep() = Unit
}

@Suppress("UNUSED_PARAMETER")
private fun revokeObjectUrl(url: String): Unit = js("URL.revokeObjectURL(url)")
