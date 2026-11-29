package com.pocketvcr.feature.player.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import com.pocketvcr.ui.hardware.LocalHardwareSet

/**
 * A camera's viewfinder has no tube to hear.
 */
@Composable
internal fun TubeSwitchEffect(
  on: Boolean,
  onSwitch: (Boolean) -> Unit,
) {
  val heard = !LocalHardwareSet.current.television.viewfinder
  val switched by rememberUpdatedState(onSwitch)
  var was by remember { mutableStateOf(on) }
  LaunchedEffect(on) {
    if (on != was) {
      was = on
      if (heard) switched(on)
    }
  }
}
