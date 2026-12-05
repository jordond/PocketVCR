package com.pocketvcr.core.data.tape.db

import androidx.room3.AutoMigration
import androidx.room3.ConstructedBy
import androidx.room3.Database
import androidx.room3.RoomDatabase
import androidx.room3.RoomDatabaseConstructor

@Database(
  entities = [TapeEntity::class, TapePartEntity::class],
  version = 3,
  exportSchema = true,
  autoMigrations = [
    AutoMigration(from = 1, to = 2, spec = RestoredPartIndex::class),
    AutoMigration(from = 2, to = 3),
  ],
)
@ConstructedBy(TapeDatabaseConstructor::class)
internal abstract class TapeDatabase : RoomDatabase() {
  abstract fun tapes(): TapeDao
}

// Room's processor writes the actual object for each platform.
@Suppress("KotlinNoActualForExpect", "RedundantSuppression")
internal expect object TapeDatabaseConstructor : RoomDatabaseConstructor<TapeDatabase> {
  override fun initialize(): TapeDatabase
}
