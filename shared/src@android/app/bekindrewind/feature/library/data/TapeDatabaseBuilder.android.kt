package app.bekindrewind.feature.library.data

import androidx.room3.Room
import androidx.room3.RoomDatabase
import app.bekindrewind.feature.library.data.db.TapeDatabase
import io.github.vinceglb.filekit.FileKit
import io.github.vinceglb.filekit.context

internal actual fun tapeDatabaseBuilder(): RoomDatabase.Builder<TapeDatabase> =
  Room.databaseBuilder<TapeDatabase>(
    context = FileKit.context,
    name = FileKit.context.getDatabasePath(TapeDatabaseName).absolutePath,
  )
