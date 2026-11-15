package com.pocketvcr.core.platform.app

/** True in a build made for development. Desktop is always one, and web cannot say. */
internal expect val debugBuild: Boolean
