package com.pocketvcr.feature.library.data.db

import androidx.room3.ConstructedBy
import androidx.room3.Database
import androidx.room3.RoomDatabase
import androidx.room3.RoomDatabaseConstructor

@Database(
  entities = [TapeEntity::class, TapePartEntity::class],
  version = 1,
  exportSchema = true,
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
