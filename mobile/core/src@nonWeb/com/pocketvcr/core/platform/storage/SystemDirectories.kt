package com.pocketvcr.core.platform.storage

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
 * Makes directories with okio, not FileKit's kotlinx-io `createDirectories`. That one fails every caller
 * but the first when several ask at once, since it does not take "File exists" as made, and on iOS walks
 * up with `dirname(3)`, which shares one buffer between threads. okio does neither, so callers need no lock.
 */
internal class SystemDirectories(
  private val files: FileSystem,
) : StorageDirectories {
  override fun ensure(directory: PlatformFile) {
    val path = directory.path.toPath()
    files.createDirectories(path)
    // On iOS okio takes a file of that name for the directory, since both answer "File exists". okio
    // reads a path's metadata without following a link, so a link to a directory is followed first.
    val made = files.metadataOrNull(files.canonicalize(path))
    if (made?.isDirectory != true) throw IOException("$path is not a directory")
  }
}

@BindingContainer
@ContributesTo(AppScope::class)
internal object DirectoriesBindings {
  @Provides
  fun provideDirectories(): StorageDirectories = SystemDirectories(FileSystem.SYSTEM)
}
