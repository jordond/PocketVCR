package app.bekindrewind.core.platform.files

import io.github.vinceglb.filekit.FileKit
import io.github.vinceglb.filekit.PlatformFile
import io.github.vinceglb.filekit.databasesDir
import io.github.vinceglb.filekit.path

/** Where the database called [name] is kept in the app's own storage. */
fun databasePath(name: String): String = PlatformFile(FileKit.databasesDir, name).path
