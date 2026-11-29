package com.pocketvcr.core.model.config

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject

/**
 * Says what the store's entry points show, compiled in as its defaults. The server does targeting and
 * assignment, so the values are already the ones meant for this install.
 *
 * Every id is a string and every field has a default, so a document written for a later release reads on
 * this one. A part this release cannot read (a promo with no id, a value of the wrong type) is skipped and
 * the rest stands. The typed views ([Placement], [StoreTarget], [PromoTag], [Audience]) skip what this
 * release cannot name.
 */
@Immutable
@Serializable
internal data class RemoteConfig(
  @Serializable(with = SchemaSerializer::class) val schema: Int = CurrentSchema,
  @Serializable(with = StoreDisplaySerializer::class) val store: StoreDisplay = StoreDisplay(),
  @Serializable(with = AssignmentsSerializer::class) val experiments: List<Assignment> = emptyList(),
) {
  companion object {
    /**
     * Gives null, not the default, when [text] is not a JSON object, so a document that cannot be read never
     * replaces a good one. A caller that wants the default says so.
     */
    fun parse(text: String): RemoteConfig? {
      val element =
        try {
          RemoteConfigJson.parseToJsonElement(text)
        } catch (_: IllegalArgumentException) {
          return null
        }
      if (element !is JsonObject) return null
      return try {
        RemoteConfigJson.decodeFromJsonElement(serializer(), element)
      } catch (_: IllegalArgumentException) {
        null
      }
    }
  }
}

// Drops an unknown key and reads a null as the field's default. LenientSerializers.kt skips a wrong type.
private val RemoteConfigJson: Json =
  Json {
    ignoreUnknownKeys = true
    coerceInputValues = true
    explicitNulls = false
  }
