package com.pocketvcr.core.platform.library

import androidx.compose.runtime.Composable

@Composable
internal actual fun rememberPhotoSelection(onClosed: () -> Unit): (() -> Unit)? = null
