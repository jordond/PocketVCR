package app.bekindrewind.core.platform.display

import androidx.compose.runtime.Composable

/**
 * Hides the status bar and the navigation bar or home indicator for as long as [hidden] is true,
 * and gives them back when it is false or the effect leaves. A swipe from the edge still shows
 * them for a moment. It does nothing on desktop and web.
 */
@Composable
expect fun HideSystemBarsEffect(hidden: Boolean)

/**
 * Draws the status bar and navigation bar icons in a light colour for as long as it is in the
 * composition, so they can be read on a dark ground. Without it they are dark. Only Android needs
 * it: iOS picks the colour from what is under the bar, and desktop and web have no such bars.
 */
@Composable
expect fun PaleSystemBarIconsEffect()
