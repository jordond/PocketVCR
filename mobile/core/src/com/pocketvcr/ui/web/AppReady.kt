package com.pocketvcr.ui.web

import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Tells the page that the app has drawn its first screen, so the page's loading screen can go
 *. Only the web entry provides one; everywhere else it does nothing. It may be called more
 * than once, and the page acts on the first.
 */
val LocalAppReady = staticCompositionLocalOf<() -> Unit> { {} }
