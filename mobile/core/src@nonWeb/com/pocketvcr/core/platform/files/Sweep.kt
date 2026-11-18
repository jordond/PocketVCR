package com.pocketvcr.core.platform.files

import co.touchlab.kermit.Logger
import io.github.vinceglb.filekit.PlatformFile
import io.github.vinceglb.filekit.delete
import io.github.vinceglb.filekit.exists
import io.github.vinceglb.filekit.list
import kotlinx.coroutines.CancellationException

/**
 * Deletes the files in this directory whose name [unwanted] picks. A sweep clears what nothing
 * needs and another may be clearing the same file, so a file that is gone already is taken as
 * deleted, and one that cannot be deleted is written to [log] and left for the next sweep rather
 * than thrown at whoever started this one.
 */
internal suspend fun PlatformFile.sweep(
  log: Logger,
  unwanted: (name: String) -> Boolean,
) {
  val files =
    try {
      if (exists()) list() else emptyList()
    } catch (failure: Exception) {
      log.w(failure) { "Could not list $fileName" }
      return
    }
  for (file in files) {
    val name = file.fileName
    if (!unwanted(name)) continue
    try {
      file.delete(mustExist = false)
    } catch (cancelled: CancellationException) {
      throw cancelled
    } catch (failure: Exception) {
      log.w(failure) { "Could not delete $name" }
    }
  }
}
