package com.pocketvcr.core.platform.storage

import io.github.vinceglb.filekit.PlatformFile
import io.github.vinceglb.filekit.exists
import io.github.vinceglb.filekit.lastModified
import io.github.vinceglb.filekit.size

internal fun fileStamp(file: PlatformFile): String? =
  if (file.exists()) "${file.size()}-${file.lastModified().toEpochMilliseconds()}" else null
