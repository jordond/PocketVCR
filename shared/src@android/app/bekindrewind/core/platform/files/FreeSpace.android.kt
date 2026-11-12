package app.bekindrewind.core.platform.files

import android.os.StatFs
import io.github.vinceglb.filekit.FileKit
import io.github.vinceglb.filekit.cacheDir
import io.github.vinceglb.filekit.path

internal actual fun platformFreeSpace(): FreeSpace = FreeSpace { StatFs(FileKit.cacheDir.path).availableBytes }
