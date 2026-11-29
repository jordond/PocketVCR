package com.pocketvcr.core.platform.storage

import io.github.vinceglb.filekit.FileKit
import io.github.vinceglb.filekit.PlatformFile
import io.github.vinceglb.filekit.filesDir

internal actual fun copiesDirectory(): PlatformFile = PlatformFile(FileKit.filesDir, CopiesDirectory)
