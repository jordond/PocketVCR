package com.pocketvcr.core.platform.files

import com.pocketvcr.core.domain.tape.VideoRef
import kotlin.time.Instant

class FakeExportFiles : ExportFiles {
  val created = mutableListOf<VideoRef>()
  val deleted = mutableListOf<VideoRef>()
  val dated = mutableListOf<Pair<VideoRef, Instant>>()
  var sweeps = 0

  /** When set, making an output fails with it. */
  var failure: Throwable? = null

  override fun newOutput(name: String): VideoRef {
    failure?.let { throw it }
    return VideoRef.File("$name.mp4").also { created += it }
  }

  override suspend fun date(
    output: VideoRef,
    at: Instant,
  ) {
    dated += output to at
  }

  override suspend fun delete(output: VideoRef) {
    deleted += output
  }

  /** The size every output is said to have. */
  var bytes: Long? = null

  override suspend fun size(output: VideoRef): Long? = bytes

  override suspend fun sweep() {
    sweeps++
  }
}
