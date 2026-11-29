package com.pocketvcr.core.platform.display

import androidx.compose.runtime.Composable

/**
 * Does nothing on desktop and web.
 */
@Composable
internal expect fun KeepAwakeEffect()
