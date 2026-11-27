package com.pocketvcr.core.platform.analytics

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

/** One event as it is queued and sent: `EventFields` in `packages/shared/src/analytics-events.ts`. */
@Serializable
internal data class QueuedEvent(
  /** The event's own UUID. A batch sent twice is stored once. */
  val id: String,
  val name: String,
  val session: String,
  /** The device's clock when it was recorded, in epoch milliseconds. */
  val ts: Long,
  val standing: String,
  val props: JsonObject,
)

/** What is true of the device for a whole batch: `EventBatch` without its events. */
@Serializable
internal data class BatchHead(
  /** The analytics ID. */
  val install: String,
  val platform: String,
  val version: String,
  val build: String,
  val os: String,
  val model: String,
  val language: String,
  val form: String,
  val debug: Boolean,
)

internal val WireJson =
  Json {
    encodeDefaults = true
    ignoreUnknownKeys = true
  }

/**
 * The body of `POST /v1/events`: the head's fields beside `events`, and [sentAt], this device's
 * clock now. The server sets it against its own clock and takes the difference off each event's
 * time, so a phone whose clock is wrong is still counted on the right day.
 */
internal fun batchBody(
  head: BatchHead,
  events: List<QueuedEvent>,
  sentAt: Long,
): String =
  buildJsonObject {
    WireJson.encodeToJsonElement(head).jsonObject.forEach { (key, value) -> put(key, value) }
    put("sent", sentAt)
    putJsonArray("events") { events.forEach { add(WireJson.encodeToJsonElement(it)) } }
  }.toString()

/** The body of `DELETE /v1/events`. */
internal fun erasureBody(install: String): String = buildJsonObject { put("install", install) }.toString()

/** What the platform says of the device. Each is cleaned to what the server reads ([cleaned]). */
internal data class DeviceFacts(
  /** The operating system's version, of which the major part is sent. */
  val os: String,
  /** The model as the platform names it, such as `SM-F966B` or `iPhone17,2`. */
  val model: String,
  val form: FormFactor,
)

internal enum class FormFactor(
  val wire: String,
) {
  Phone("phone"),
  Tablet("tablet"),
  Foldable("foldable"),
}

private val Digits = Regex("^\\d{1,3}")
private val VersionShape = Regex("^\\d{1,4}(?:\\.\\d{1,4}){1,3}")
private val BuildShape = Regex("^\\d{1,9}$")
private val LanguageShape = Regex("^[a-z]{2,3}$")
private val NotInModel = Regex("[^A-Za-z0-9 ,._()+/-]")
private const val MaxModel = 40

/**
 * The fields of a batch's head in the shapes the server takes, since a head it cannot read refuses
 * the whole batch: a version with a suffix loses it, and a model loses any character outside the
 * plain ones.
 */
internal object Cleaned {
  fun os(text: String): String = Digits.find(text)?.value ?: "0"

  fun version(text: String?): String = text?.let(VersionShape::find)?.value ?: "0.0"

  fun build(text: String?): String = text?.takeIf(BuildShape::matches) ?: "0"

  fun language(tag: String): String =
    tag
      .substringBefore('-')
      .substringBefore('_')
      .lowercase()
      .takeIf(LanguageShape::matches) ?: "und"

  fun model(text: String): String {
    val plain =
      text
        .replace(NotInModel, " ")
        .trim()
        .take(MaxModel)
        .trim()
    return plain.takeIf { it.isNotEmpty() && it.first().isLetterOrDigit() } ?: "unknown"
  }
}
