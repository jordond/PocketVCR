package com.pocketvcr.core.data.tape

import androidx.room3.RoomDatabase
import com.pocketvcr.core.data.tape.db.TapeDatabase

internal const val TapeDatabaseName = "tapes.db"

internal expect fun tapeDatabaseBuilder(): RoomDatabase.Builder<TapeDatabase>
