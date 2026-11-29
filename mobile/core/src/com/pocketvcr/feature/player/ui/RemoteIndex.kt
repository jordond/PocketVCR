package com.pocketvcr.feature.player.ui

import androidx.compose.runtime.Immutable

/**
 * Counts from 1.
 */
@Immutable
internal data class RemoteIndex(
  val number: Int,
  val live: Boolean,
)
