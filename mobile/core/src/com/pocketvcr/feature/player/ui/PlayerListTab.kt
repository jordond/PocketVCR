package com.pocketvcr.feature.player.ui

import androidx.compose.runtime.Immutable

/**
 * Counts from 1, out of the videos that play.
 */
@Immutable
internal data class PlayerListTab(
  val number: Int,
  val of: Int,
)
