package com.pocketvcr.feature.trim.ui

import com.pocketvcr.core.model.tape.prepare.PrepareProgress

/**
 * Goes from download to copy, and not back.
 */
internal enum class PrepareStage { Download, Copy }

internal val PrepareProgress.stage: PrepareStage?
  get() =
    when (this) {
      is PrepareProgress.Downloading -> PrepareStage.Download
      is PrepareProgress.Copying -> PrepareStage.Copy
      PrepareProgress.Waiting, PrepareProgress.Ready, PrepareProgress.Stopped, is PrepareProgress.Failed -> null
    }
