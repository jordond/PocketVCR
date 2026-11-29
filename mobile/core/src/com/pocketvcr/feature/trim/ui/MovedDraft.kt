package com.pocketvcr.feature.trim.ui

internal data class MovedDraft(
  val draft: TrimDraft,
  val stop: TabLimit? = null,
)
