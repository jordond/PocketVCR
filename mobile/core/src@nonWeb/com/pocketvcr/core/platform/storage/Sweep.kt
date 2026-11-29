package com.pocketvcr.core.platform.storage

import co.touchlab.kermit.Logger
import com.pocketvcr.core.ktx.nullOnFailure
import io.github.vinceglb.filekit.PlatformFile
import io.github.vinceglb.filekit.delete
import io.github.vinceglb.filekit.exists
import io.github.vinceglb.filekit.list

/**
 * Deletes the files whose name [unwanted] picks. Another sweep may be clearing the same file, so one
 * already gone counts as deleted, and one that cannot be deleted is logged and left, not thrown.
 */
internal suspend fun PlatformFile.sweep(
  log: Logger,
  unwanted: (name: String) -> Boolean,
) {
  val files =
    nullOnFailure(log, "Could not list a directory to sweep") { if (exists()) list() else emptyList() } ?: return
  for (file in files) {
    val name = file.fileName
    if (!unwanted(name)) continue
    nullOnFailure(log, "Could not delete a swept file") { file.delete(mustExist = false) }
  }
}
