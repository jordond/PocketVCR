package com.pocketvcr.core.platform.files

import io.github.vinceglb.filekit.PlatformFile

/** Makes the directories the app keeps its files in, for every store that writes to one. */
fun interface Directories {
  /**
   * Returns once [directory] is there, with the directories above it, however many callers ask at
   * once. Throws when it cannot be made, as when a file has its name.
   */
  fun ensure(directory: PlatformFile)
}
