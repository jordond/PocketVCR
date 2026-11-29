package com.pocketvcr.core.di

import dev.zacsweers.metro.Qualifier

/**
 * Runs work the platform takes on its main thread only, such as UIKit's feedback generators or RevenueCat's
 * setup. Desktop and web call nothing on it.
 */
@Qualifier
internal annotation class MainDispatcher
