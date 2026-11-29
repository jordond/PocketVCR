package com.pocketvcr.core.platform.background

import androidx.compose.runtime.Composable

@Composable
internal actual fun rememberNotificationPermission(onDone: () -> Unit): () -> Unit = onDone
