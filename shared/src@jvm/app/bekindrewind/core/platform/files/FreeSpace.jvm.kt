package app.bekindrewind.core.platform.files

import io.github.vinceglb.filekit.FileKit
import io.github.vinceglb.filekit.cacheDir
import io.github.vinceglb.filekit.path
import java.io.File

internal actual fun platformFreeSpace(): FreeSpace = FreeSpace { File(FileKit.cacheDir.path).usableSpace }
