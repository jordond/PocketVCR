package com.pocketvcr.core.model.membership

import androidx.compose.runtime.Immutable

@Immutable
internal data class RestoreState(
  val restoring: Boolean = false,
  val notice: RestoreNotice? = null,
)
