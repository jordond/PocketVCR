package com.pocketvcr.core.data.analytics

import com.pocketvcr.core.model.membership.Standing
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

/**
 * Mirrors `EventFields` in `packages/shared/src/analytics-events.ts`. [id] is the event's own UUID, so
 * a batch sent twice is stored once, and [ts] is the device's clock at recording, in epoch milliseconds.
 */
@Serializable
internal data class QueuedEvent(
  val id: String,
  val name: String,
  val session: String,
  val ts: Long,
  val standing: String,
  val props: JsonObject,
)

/**
 * Mirrors `EventBatch` without its events: what is true of the device for a whole batch. [install] is
 * the analytics ID.
 */
@Serializable
internal data class BatchHead(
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
 * Builds the body of `POST /v1/events`: the head's fields beside `events`, and [sentAt], this device's
 * clock now. The server sets it against its own clock and takes the difference off each event's time,
 * so a phone whose clock is wrong is still counted on the right day.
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

private val Digits = Regex("^\\d{1,3}")
private val VersionShape = Regex("^\\d{1,4}(?:\\.\\d{1,4}){1,3}")
private val BuildShape = Regex("^\\d{1,9}$")
private val LanguageShape = Regex("^[a-z]{2,3}$")
private val NotInModel = Regex("[^A-Za-z0-9 ,._()+/-]")
private const val MaxModel = 40

/**
 * Puts each field in the shape the server takes, since a head it cannot read refuses the whole batch:
 * a version with a suffix loses it, and a model loses any character outside the plain ones.
 */
internal object HeadFields {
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

internal val Standing.wire: String
  get() =
    // Own the Store goes before the card, which it includes.
    when {
      ownership.ownsTheStore -> "owner"
      isMember -> "member"
      else -> "guest"
    }
