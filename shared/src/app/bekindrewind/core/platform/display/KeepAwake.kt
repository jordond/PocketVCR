package app.bekindrewind.core.platform.display

import androidx.compose.runtime.Composable

/** Keeps the display on for as long as it is in the composition. It does nothing on desktop and web. */
@Composable
expect fun KeepAwakeEffect()
