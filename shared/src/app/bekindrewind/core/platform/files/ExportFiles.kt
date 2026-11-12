package app.bekindrewind.core.platform.files

import app.bekindrewind.core.domain.tape.VideoRef

/** The places an export is written to before it is saved anywhere. They are not kept. */
interface ExportFiles {
  /** Where an export called [name] is to be written, replacing an earlier one of that name. */
  fun newOutput(name: String): VideoRef

  suspend fun delete(output: VideoRef)

  /** Deletes every output, for the start of a session, when no export can still be using one. */
  suspend fun sweep()
}
