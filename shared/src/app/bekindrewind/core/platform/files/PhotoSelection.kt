package app.bekindrewind.core.platform.files

import androidx.compose.runtime.Composable

/**
 * Opens the system's list of the photos the app may see, for a limited photo library. It is
 * null where there is no such list. [onClosed] is called when the list closes.
 */
@Composable
expect fun rememberPhotoSelection(onClosed: () -> Unit): (() -> Unit)?
