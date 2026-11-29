package com.pocketvcr.core.domain.export

import com.pocketvcr.core.model.export.ExportRequest
import com.pocketvcr.core.model.export.ExportState
import kotlinx.coroutines.flow.StateFlow

/**
 * Belongs to the app and not to the export screen, because an export goes on when the user leaves the screen.
 */
internal interface ExportSession {
  val state: StateFlow<ExportState>

  /**
   * Null when no export was started.
   */
  val request: ExportRequest?

  /**
   * Ignored while an export is [ExportState.Running].
   */
  fun start(request: ExportRequest)

  /**
   * Deletes the partial file and goes back to [ExportState.Idle].
   */
  fun cancel()

  /**
   * Deletes the file of a finished or failed export and goes back to [ExportState.Idle].
   */
  fun discard()
}
