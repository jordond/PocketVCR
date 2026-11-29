package com.pocketvcr.core.platform.app

/**
 * Desktop is always a debug build, and web cannot say.
 */
internal expect val debugBuild: Boolean
