package com.pocketvcr.app

import androidx.compose.runtime.Composable

/**
 * Every screen is drawn inside the frame: the web app's counter frame, or elsewhere [NoFrame], which draws the
 * screens as they are. The taping is drawn above the frame, not in it, since its rects are in root
 * coordinates.
 */
internal typealias AppFrame = @Composable (content: @Composable () -> Unit) -> Unit

internal val NoFrame: AppFrame = { content -> content() }
