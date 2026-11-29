package com.pocketvcr.core.platform.background

import androidx.compose.runtime.Composable

/**
 * Runs the latest [onDone] once answered, or at once with nothing to ask, so a rebuilt screen loses no answer.
 */
@Composable
internal expect fun rememberNotificationPermission(onDone: () -> Unit): () -> Unit
