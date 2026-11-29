package com.pocketvcr.feature.trim.ui

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import kotlin.time.Duration

@Immutable
internal class CloseUpFrame(
  val at: Duration,
  val image: ImageBitmap,
)
