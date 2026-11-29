package com.pocketvcr.ui.web

import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Tells the page the app has drawn its first screen, so its loading screen can go. Only the web entry provides one.
 * It may be called more than once: the page acts on the first.
 */
internal val LocalAppReady = staticCompositionLocalOf<() -> Unit> { {} }
