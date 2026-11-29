package com.pocketvcr.feature.library.ui.grid

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.model.tape.Tape

@Immutable
internal data class AddTarget(
  val tape: Tape,
)
