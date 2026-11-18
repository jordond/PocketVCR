package com.pocketvcr.core.platform.files

import io.github.vinceglb.filekit.PlatformFile
import io.github.vinceglb.filekit.path

/**
 * The name of the file at [path]: what follows its last separator, which is `\` as well as `/`
 * since the desktop app runs on Windows. No name the app gives a file holds either.
 */
internal fun fileNameOf(path: String): String = path.trimEnd(::isSeparator).takeLastWhile { !isSeparator(it) }

private fun isSeparator(char: Char): Boolean = char == '/' || char == '\\'

/**
 * This file's name, read from its path in Kotlin. FileKit's `name` and `parent()` are kotlinx-io's
 * `Path.name` and `Path.parent`, which on iOS are `basename(3)` and `dirname(3)`: each shares one
 * buffer between threads, so two threads reading names at once get each other's, or half of one.
 * A name decides what a sweep deletes, so nothing in the app reads those two (FileNameReadsTest).
 */
internal val PlatformFile.fileName: String
  get() = fileNameOf(path)
