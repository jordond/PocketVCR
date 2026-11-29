package com.pocketvcr.core.di

import dev.zacsweers.metro.Qualifier

/**
 * Reads bundled resources. Common code has no Dispatchers.IO.
 */
@Qualifier
internal annotation class ResourceDispatcher
