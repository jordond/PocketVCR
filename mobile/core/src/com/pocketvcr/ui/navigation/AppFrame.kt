package com.pocketvcr.ui.navigation

import androidx.compose.runtime.Composable
import androidx.navigation3.runtime.NavKey

/**
 * What every screen is drawn inside, given the route on top ([top], null before the first). The
 * web app's counter frame is one; elsewhere there is none, and [NoFrame] draws the screens
 * as they are. The taping is drawn above the frame, not in it, since its rects are in root
 * coordinates.
 */
typealias AppFrame = @Composable (top: NavKey?, content: @Composable () -> Unit) -> Unit

val NoFrame: AppFrame = { _, content -> content() }
