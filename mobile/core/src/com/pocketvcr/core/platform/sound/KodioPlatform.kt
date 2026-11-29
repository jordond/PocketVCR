package com.pocketvcr.core.platform.sound

/**
 * Safe to call more than once.
 */
internal expect fun initAudioPlatform()

/**
 * False where sound has not been tried, so those platforms stay silent.
 */
internal expect val audioPlatformPlays: Boolean
