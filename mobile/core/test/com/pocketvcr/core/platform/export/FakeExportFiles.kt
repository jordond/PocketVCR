package com.pocketvcr.core.platform.export

import com.pocketvcr.core.model.tape.video.VideoRef
import kotlin.time.Instant

internal class FakeExportFiles : ExportFiles {
  val created = mutableListOf<VideoRef>()
  val deleted = mutableListOf<VideoRef>()
  val dated = mutableListOf<Pair<VideoRef, Instant>>()
  var sweeps = 0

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

  var bytes: Long? = null

  override suspend fun size(output: VideoRef): Long? = bytes

  override suspend fun sweep() {
    sweeps++
  }
}
