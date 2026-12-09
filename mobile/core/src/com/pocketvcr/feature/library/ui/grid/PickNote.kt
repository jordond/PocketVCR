package com.pocketvcr.feature.library.ui.grid

import androidx.compose.runtime.Immutable

/**
 * Lists the notes most pressing first.
 */
internal enum class PickNote { None, Tap, InCloud }

@Immutable
internal sealed interface PickAction {
  data object None : PickAction

  data class Put(
    val count: Int,
  ) : PickAction

  data class Add(
    val count: Int,
  ) : PickAction

  val enabled: Boolean get() = this !is None
}
