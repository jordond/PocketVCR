package com.pocketvcr.ui.locals

import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Tells the platform the first screen has its content, so Android can take its splash screen down. The
 * shelf calls it once its tapes are read; the navigation host calls it for any other first screen.
 */
internal val LocalLaunchReady: ProvidableCompositionLocal<() -> Unit> = staticCompositionLocalOf { {} }
