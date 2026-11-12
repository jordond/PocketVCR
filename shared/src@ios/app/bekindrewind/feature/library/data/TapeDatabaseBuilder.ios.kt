package app.bekindrewind.feature.library.data

import androidx.room3.Room
import androidx.room3.RoomDatabase
import app.bekindrewind.core.platform.files.databasePath
import app.bekindrewind.feature.library.data.db.TapeDatabase

internal actual fun tapeDatabaseBuilder(): RoomDatabase.Builder<TapeDatabase> =
  Room.databaseBuilder<TapeDatabase>(name = databasePath(TapeDatabaseName))
