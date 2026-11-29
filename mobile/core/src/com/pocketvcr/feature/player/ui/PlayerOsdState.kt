package com.pocketvcr.feature.player.ui

import androidx.compose.runtime.Immutable

@Immutable
internal data class PlayerOsdState(
  val visible: Boolean = false,
  val always: Boolean = false,
  val dateStamp: Boolean = true,
  val trackingShown: Boolean = false,
  val speedShown: Boolean = false,
)
