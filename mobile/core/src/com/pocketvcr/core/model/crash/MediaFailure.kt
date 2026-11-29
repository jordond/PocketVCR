package com.pocketvcr.core.model.crash

import com.pocketvcr.core.model.media.MediaError

internal data class MediaFailure(
  val error: MediaError,
  val trigger: FailureTrigger,
  val decoder: String? = null,
  val code: String? = null,
  val context: Map<String, String> = emptyMap(),
)

internal fun MediaFailure.with(detail: FailureDetail?): MediaFailure =
  if (detail == null) this else copy(decoder = detail.decoder, code = detail.code, context = detail.context)
