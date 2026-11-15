package com.pocketvcr.feature.library.data.db

import androidx.room3.AutoMigration
import androidx.room3.ConstructedBy
import androidx.room3.Database
import androidx.room3.DeleteColumn
import androidx.room3.RoomDatabase
import androidx.room3.RoomDatabaseConstructor
import androidx.room3.migration.AutoMigrationSpec

@Database(
  entities = [TapeEntity::class],
  version = 5,
  exportSchema = true,
  autoMigrations = [
    AutoMigration(from = 1, to = 2),
    AutoMigration(from = 2, to = 3),
    AutoMigration(from = 3, to = 4, spec = DropEjectedRewound::class),
    AutoMigration(from = 4, to = 5),
  ],
)
@ConstructedBy(TapeDatabaseConstructor::class)
internal abstract class TapeDatabase : RoomDatabase() {
  abstract fun tapes(): TapeDao
}

@DeleteColumn(tableName = "tape", columnName = "ejectedRewound")
internal class DropEjectedRewound : AutoMigrationSpec

// Room's processor writes the actual object for each platform.
@Suppress("KotlinNoActualForExpect", "RedundantSuppression")
internal expect object TapeDatabaseConstructor : RoomDatabaseConstructor<TapeDatabase> {
  override fun initialize(): TapeDatabase
}
