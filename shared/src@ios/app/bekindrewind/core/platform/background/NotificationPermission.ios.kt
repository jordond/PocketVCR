package app.bekindrewind.core.platform.background

import androidx.compose.runtime.Composable

@Composable
actual fun rememberNotificationPermission(onDone: () -> Unit): () -> Unit = onDone
