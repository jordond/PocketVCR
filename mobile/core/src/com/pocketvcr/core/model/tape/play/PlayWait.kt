package com.pocketvcr.core.model.tape.play

import androidx.compose.runtime.Immutable

@Immutable
internal sealed interface PlayWait {
  data object Waiting : PlayWait

  data class Downloading(
    val fraction: Float,
  ) : PlayWait

  data class Copying(
    val fraction: Float,
  ) : PlayWait
}
