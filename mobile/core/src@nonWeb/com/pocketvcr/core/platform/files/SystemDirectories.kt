package com.pocketvcr.core.platform.files

import com.pocketvcr.core.di.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import io.github.vinceglb.filekit.PlatformFile
import io.github.vinceglb.filekit.path
import okio.FileSystem
import okio.IOException
import okio.Path.Companion.toPath

/**
 * Makes a directory with okio, and not with FileKit's `createDirectories`, which is kotlinx-io's.
 * That one looks for the directory and then makes what is missing, and does not take "File exists"
 * for an answer: when a list asks for all its pictures at once and their directory is not there
 * yet, every caller but the first fails. It also walks up the path with `Path.parent`, which on
 * iOS is `dirname(3)` and shares one buffer between threads. okio takes "File exists" as made and
 * reads a path's parent in Kotlin, so any number of callers can ask at once without a lock.
 */
internal class SystemDirectories(
  private val files: FileSystem,
) : Directories {
  override fun ensure(directory: PlatformFile) {
    val path = directory.path.toPath()
    files.createDirectories(path)
    // On iOS okio takes a file of that name for the directory, since both answer "File exists".
    // okio reads a path's own metadata without following a link, so a link to a directory is
    // followed first.
    val made = files.metadataOrNull(files.canonicalize(path))
    if (made?.isDirectory != true) throw IOException("$path is not a directory")
  }
}

@BindingContainer
@ContributesTo(AppScope::class)
internal object DirectoriesModule {
  @Provides
  fun provideDirectories(): Directories = SystemDirectories(FileSystem.SYSTEM)
}
