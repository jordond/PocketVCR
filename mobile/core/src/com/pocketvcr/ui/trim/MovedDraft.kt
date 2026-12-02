package com.pocketvcr.ui.trim

internal data class MovedDraft(
  val draft: TrimDraft,
  val stop: TabLimit? = null,
)
