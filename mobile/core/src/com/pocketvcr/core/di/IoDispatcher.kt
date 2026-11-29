package com.pocketvcr.core.di

import dev.zacsweers.metro.Qualifier

/**
 * Runs file work. Common code has no Dispatchers.IO, and the web has no files to wait for.
 */
@Qualifier
internal annotation class IoDispatcher
