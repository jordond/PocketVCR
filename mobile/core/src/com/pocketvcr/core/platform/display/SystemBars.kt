package com.pocketvcr.core.platform.display

import androidx.compose.runtime.Composable

/**
 * A swipe from the edge still shows the bars for a moment. Does nothing on desktop and web.
 */
@Composable
internal expect fun HideSystemBarsEffect(hidden: Boolean)

/**
 * Only Android needs it: iOS picks the bar colour from what is under the bar.
 */
@Composable
internal expect fun PaleSystemBarIconsEffect()
