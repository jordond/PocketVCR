package com.pocketvcr.core.data.analytics

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals

class HeadFieldsTest {
  @Test
  fun os_isItsMajorVersion() {
    assertEquals(listOf("16", "18", "0"), listOf("16", "18.3.1", "Tiramisu").map(HeadFields::os))
  }

  @Test
  fun version_losesItsSuffix() {
    assertEquals(
      listOf("1.2.0", "1.2", "0.0", "0.0"),
      listOf("1.2.0-debug", "1.2", "dev", null).map(HeadFields::version),
    )
  }

  @Test
  fun build_isANumberOrNought() {
    assertEquals(listOf("42", "0", "0"), listOf("42", "42-debug", null).map(HeadFields::build))
  }

  @Test
  fun language_isTheLanguageAlone() {
    assertEquals(listOf("en", "fr", "fil", "und"), listOf("en-CA", "fr_CA", "fil-PH", "").map(HeadFields::language))
  }

  @Test
  fun model_keepsPlainCharactersOnly() {
    assertEquals("SM-F966B", HeadFields.model("SM-F966B"))
    assertEquals("iPhone17,2", HeadFields.model("iPhone17,2"))
    assertEquals("Pixel 9 Pro", HeadFields.model("Pixel\n9\tPro"))
    assertEquals("unknown", HeadFields.model("éé"))
    assertEquals(40, HeadFields.model("A".repeat(60)).length)
  }

  @Test
  fun batchBody_isTheHeadsFieldsBesideTheEvents() {
    val head = BatchHead("id", "ios", "1.0", "7", "18", "iPhone17,2", "en", "phone", debug = false)
    val event = QueuedEvent("e", "copy_saved", "s", 5, "guest", JsonObject(emptyMap()))

    val body = Json.parseToJsonElement(batchBody(head, listOf(event), sentAt = 9)).jsonObject

    assertEquals(
      setOf("install", "platform", "version", "build", "os", "model", "language", "form", "debug", "sent", "events"),
      body.keys,
    )
    assertEquals(
      setOf("id", "name", "session", "ts", "standing", "props"),
      body
        .getValue("events")
        .jsonArray
        .single()
        .jsonObject.keys,
    )
  }
}
