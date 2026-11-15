package com.pocketvcr.ui.ktx

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

private class Last<T>(
  var value: T?,
)

/** [value], or the last value it had that was not null, so what is leaving the screen keeps its content while it goes. */
@Composable
fun <T : Any> rememberLast(value: T?): T? {
  val last = remember { Last(value) }
  if (value != null) last.value = value
  return last.value
}
