package com.pocketvcr.core.data.tape.db

import androidx.room3.migration.AutoMigrationSpec
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

/**
 * Makes the index of `tape_part` again after the migration to version 2. The version 1 fixtures
 * (`mobile/fixtures`) were built without it, so a test device loaded from one holds a database with
 * no index, and Room refuses to open a migrated database that lacks an index its entities name.
 */
internal class RestoredPartIndex : AutoMigrationSpec {
  override suspend fun onPostMigrate(connection: SQLiteConnection) {
    connection.execSQL("CREATE INDEX IF NOT EXISTS `index_tape_part_tapeId` ON `tape_part` (`tapeId`)")
  }
}
