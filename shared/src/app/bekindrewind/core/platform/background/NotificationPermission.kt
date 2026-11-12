package app.bekindrewind.core.platform.background

import androidx.compose.runtime.Composable

/**
 * Asks for the permission to show the export's progress notification, with the system prompt. Calling
 * the returned function runs [onDone] when the answer is in, whatever it is, or at once when there is
 * nothing to ask. The latest [onDone] is run, so an answer that arrives after the screen was rebuilt
 * is not lost.
 */
@Composable
expect fun rememberNotificationPermission(onDone: () -> Unit): () -> Unit
