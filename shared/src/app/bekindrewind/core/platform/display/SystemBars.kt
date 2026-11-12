package app.bekindrewind.core.platform.display

import androidx.compose.runtime.Composable

/**
 * Hides the status bar and the navigation bar or home indicator for as long as [hidden] is true,
 * and gives them back when it is false or the effect leaves. A swipe from the edge still shows
 * them for a moment. It does nothing on desktop and web.
 */
@Composable
expect fun HideSystemBarsEffect(hidden: Boolean)
