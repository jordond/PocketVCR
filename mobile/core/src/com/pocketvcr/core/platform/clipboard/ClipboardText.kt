package com.pocketvcr.core.platform.clipboard

import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.Clipboard

// Compose has no common way to make a ClipEntry: each platform builds its own.
internal expect fun plainTextClipEntry(text: String): ClipEntry

internal suspend fun Clipboard.setText(text: String) = setClipEntry(plainTextClipEntry(text))
