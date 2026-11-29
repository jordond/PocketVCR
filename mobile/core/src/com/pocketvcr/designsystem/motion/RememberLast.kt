package com.pocketvcr.designsystem.motion

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

private class Last<T>(
  var value: T?,
)

/**
 * Kept as the composition reads it, not in an effect, so the first frame without a value already has it.
 */
@Composable
internal fun <T : Any> rememberLast(value: T?): T? {
  val last = remember { Last(value) }
  if (value != null) last.value = value
  return last.value
}
