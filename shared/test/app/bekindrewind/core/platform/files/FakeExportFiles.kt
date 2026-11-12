package app.bekindrewind.core.platform.files

import app.bekindrewind.core.domain.tape.VideoRef

class FakeExportFiles : ExportFiles {
  val created = mutableListOf<VideoRef>()
  val deleted = mutableListOf<VideoRef>()
  var sweeps = 0

  /** When set, making an output fails with it. */
  var failure: Throwable? = null

  override fun newOutput(name: String): VideoRef {
    failure?.let { throw it }
    return VideoRef.File("$name.mp4").also { created += it }
  }

  override suspend fun delete(output: VideoRef) {
    deleted += output
  }

  override suspend fun sweep() {
    sweeps++
  }
}
