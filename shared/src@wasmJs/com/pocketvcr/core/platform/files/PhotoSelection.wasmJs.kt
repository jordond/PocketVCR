package com.pocketvcr.core.platform.files

import androidx.compose.runtime.Composable

@Composable
actual fun rememberPhotoSelection(onClosed: () -> Unit): (() -> Unit)? = null
