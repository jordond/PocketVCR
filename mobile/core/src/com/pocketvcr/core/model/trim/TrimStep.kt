package com.pocketvcr.core.model.trim

import com.pocketvcr.core.model.tape.prepare.PrepareProgress

internal sealed interface TrimStep {
  data class Numbered(
    val numbering: PartNumbering,
  ) : TrimStep

  data class Shaped(
    val aspect: Float,
  ) : TrimStep

  data class Preparing(
    val progress: PrepareProgress,
  ) : TrimStep
}
