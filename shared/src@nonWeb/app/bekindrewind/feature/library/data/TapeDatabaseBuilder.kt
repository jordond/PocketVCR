package app.bekindrewind.feature.library.data

import androidx.room3.RoomDatabase
import app.bekindrewind.feature.library.data.db.TapeDatabase

internal const val TapeDatabaseName = "tapes.db"

/** Each platform opens a database file in its own way, and Android needs its context to. */
internal expect fun tapeDatabaseBuilder(): RoomDatabase.Builder<TapeDatabase>
