package com.pocketvcr.core.platform.storage

import io.github.vinceglb.filekit.PlatformFile
import io.github.vinceglb.filekit.path

/**
 * Splits on `\` as well as `/`, since the desktop app runs on Windows. No name the app gives a file holds
 * either.
 */
internal fun fileNameOf(path: String): String = path.trimEnd(::isSeparator).takeLastWhile { !isSeparator(it) }

private fun isSeparator(char: Char): Boolean = char == '/' || char == '\\'

/**
 * Reads the name in Kotlin. FileKit's `name` and `parent()` are kotlinx-io's, which on iOS call
 * `basename(3)` and `dirname(3)` and share one buffer between threads, so two threads get each other's
 * names. A name decides what a sweep deletes, so nothing in the app reads those two.
 */
internal val PlatformFile.fileName: String
  get() = fileNameOf(path)
