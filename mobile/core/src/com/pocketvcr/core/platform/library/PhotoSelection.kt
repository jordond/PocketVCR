package com.pocketvcr.core.platform.library

import androidx.compose.runtime.Composable

/**
 * Opens the system's list of photos a limited library shares. Null where there is none.
 */
@Composable
internal expect fun rememberPhotoSelection(onClosed: () -> Unit): (() -> Unit)?
