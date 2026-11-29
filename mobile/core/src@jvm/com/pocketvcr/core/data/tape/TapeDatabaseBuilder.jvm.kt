package com.pocketvcr.core.data.tape

import androidx.room3.Room
import androidx.room3.RoomDatabase
import com.pocketvcr.core.data.tape.db.TapeDatabase
import com.pocketvcr.core.platform.storage.databasePath

internal actual fun tapeDatabaseBuilder(): RoomDatabase.Builder<TapeDatabase> =
  Room.databaseBuilder<TapeDatabase>(name = databasePath(TapeDatabaseName))
