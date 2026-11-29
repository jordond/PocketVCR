package com.pocketvcr.core.model.crash

internal data class FailureDetail(
  val decoder: String?,
  val code: String?,
  val context: Map<String, String>,
)
