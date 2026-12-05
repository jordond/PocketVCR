package com.pocketvcr.core.data.tape

import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import com.pocketvcr.core.data.tape.db.TapeDatabase
import com.pocketvcr.core.model.tape.CropCentre
import com.pocketvcr.core.model.tape.NoZoom
import com.pocketvcr.core.model.tape.PictureTurn
import com.pocketvcr.core.model.tape.TapeCase
import com.pocketvcr.core.model.tape.video.VideoRef
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

private const val Schemas = "schemas/com.pocketvcr.core.data.tape.db.TapeDatabase"

/**
 * Opens a database made from an exported schema with the app's own, so every version a phone can hold
 * is shown to open and keep its tapes.
 */
class TapeDatabaseMigrationTest {
  private val file = File.createTempFile("tapes", ".db")

  @AfterTest
  fun tearDown() {
    file.delete()
  }

  // The tests run from the module or from the repository's root.
  private fun schema(version: Int): JsonObject {
    val exported =
      listOf(File(Schemas), File("mobile/core/$Schemas")).map { File(it, "$version.json") }.first { it.exists() }
    return Json
      .parseToJsonElement(exported.readText())
      .jsonObject
      .getValue("database")
      .jsonObject
  }

  private fun JsonObject.text(key: String): String = getValue(key).jsonPrimitive.content

  private fun create(
    version: Int,
    indexed: Boolean,
  ) {
    val schema = schema(version)
    val connection = BundledSQLiteDriver().open(file.path)
    try {
      schema.getValue("entities").jsonArray.map { it.jsonObject }.forEach { entity ->
        val indices = entity["indices"]?.jsonArray.orEmpty().filter { indexed }
        val statements = listOf(entity.text("createSql")) + indices.map { it.jsonObject.text("createSql") }
        statements.forEach { connection.execSQL(it.replace("\${TABLE_NAME}", entity.text("tableName"))) }
      }
      schema.getValue("setupQueries").jsonArray.forEach { connection.execSQL(it.jsonPrimitive.content) }
      connection.execSQL("PRAGMA user_version = $version")
      connection.execSQL(
        "INSERT INTO tape (id, name, frame, addedAt, labelPart, labelFromMs, frameProvisional) " +
          "VALUES ('tape', 'Holiday', '1920:1080', 1, 'part', 0, 0)",
      )
      connection.execSQL(
        "INSERT INTO tape_part (id, tapeId, position, video, sourceLengthMillis, ready, cropAt) " +
          "VALUES ('part', 'tape', 0, '${VideoRef.File("a.mp4").toJson()}', 60000, 1, 0.25)",
      )
    } finally {
      connection.close()
    }
  }

  private suspend fun opensWithItsTape(
    version: Int = 1,
    indexed: Boolean = true,
  ) {
    create(version = version, indexed = indexed)
    val database =
      Room
        .databaseBuilder<TapeDatabase>(name = file.path)
        .setDriver(BundledSQLiteDriver())
        .build()
    try {
      val row = assertNotNull(database.tapes().observe("tape").first())
      val tape = assertNotNull(row.toTape())

      assertEquals("Holiday", tape.name)
      assertEquals(0.25f, tape.parts.single().cropAt)
      assertEquals(PictureTurn.None, tape.parts.single().turn)
      assertEquals(NoZoom, tape.parts.single().zoom)
      assertEquals(CropCentre, tape.parts.single().cropAcross)
      assertEquals(PictureTurn.None, tape.labelOrigin?.turn)
      assertEquals(TapeCase.Sleeve, tape.case)
    } finally {
      database.close()
    }
  }

  @Test
  fun open_aVersion1Database_keepsItsTapesWithNoPictureTurnedOrZoomed() = runTest { opensWithItsTape(indexed = true) }

  @Test
  fun open_aVersion1DatabaseThatLostItsIndex_makesTheIndexAgain() = runTest { opensWithItsTape(indexed = false) }

  @Test
  fun open_aVersion2Database_keepsItsTapesInTheSleeve() = runTest { opensWithItsTape(version = 2) }
}
