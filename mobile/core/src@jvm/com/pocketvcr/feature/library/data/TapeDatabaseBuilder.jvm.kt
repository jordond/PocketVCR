package com.pocketvcr.feature.library.data

import androidx.room3.Room
import androidx.room3.RoomDatabase
import com.pocketvcr.core.platform.files.databasePath
import com.pocketvcr.feature.library.data.db.TapeDatabase

internal actual fun tapeDatabaseBuilder(): RoomDatabase.Builder<TapeDatabase> =
  Room.databaseBuilder<TapeDatabase>(name = databasePath(TapeDatabaseName))
