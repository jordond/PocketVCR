package com.pocketvcr.core.domain.config

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlin.jvm.JvmInline
import kotlin.time.Instant

/**
 * The display config: one typed document, compiled in as its defaults, that says what the
 * store's entry points show. Targeting and assignment are the server's, so the values here
 * are already the ones meant for this install.
 *
 * Every id is a string and every field has a default, so a document written for a later release
 * reads on this one. A part this release cannot read (a promo with no id, a value of the
 * wrong type) is skipped and the rest stands. The typed views ([Placement], [StoreTarget],
 * [PromoTag], [Audience]) skip what this release cannot name.
 */
@Immutable
@Serializable
data class RemoteConfig(
  @Serializable(with = SchemaSerializer::class) val schema: Int = CurrentSchema,
  @Serializable(with = StoreDisplaySerializer::class) val store: StoreDisplay = StoreDisplay(),
  @Serializable(with = AssignmentsSerializer::class) val experiments: List<Assignment> = emptyList(),
) {
  companion object {
    /**
     * [text] as a document, or null when it is not a JSON object at all. Null and not the
     * default, so that a document that cannot be read never replaces a good one: a caller that
     * wants the default says so.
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

/**
 * An unknown key is dropped, and a null where a field has a default reads as the default. A value
 * of the wrong type is the lenient serializers' to skip (LenientSerializers.kt).
 */
val RemoteConfigJson: Json =
  Json {
    ignoreUnknownKeys = true
    coerceInputValues = true
    explicitNulls = false
  }

@Immutable
@Serializable
data class StoreDisplay(
  /** By [Placement.key]. A placement missing here keeps the app's default for it. */
  @Serializable(with = PlacementsSerializer::class) val placements: Map<String, PlacementConfig> = emptyMap(),
  /** In priority order: for a placement, the first that survives the app's checks wins. */
  @Serializable(with = PromosSerializer::class) val promos: List<Promo> = emptyList(),
  /** Store targets in the order the store's own screen highlights them. Carried, not drawn yet. */
  @Serializable(with = TargetsSerializer::class) val featured: List<String> = emptyList(),
)

@Immutable
@Serializable
data class PlacementConfig(
  val enabled: Boolean = true,
  /** Read by its placement alone, which names the styles it knows. */
  val style: String? = null,
)

@Immutable
@Serializable
data class Promo(
  /** A promo run again under a new id shows again to those who put the old one away. */
  val id: PromoId,
  /** A [StoreTarget] as text. */
  val target: String,
  /** [Placement] keys. */
  val placements: List<String> = emptyList(),
  /** A [PromoTag] key. */
  val tag: String = PromoTag.None.key,
  /** An [Audience] key. */
  val audience: String = Audience.Anyone.key,
  val from: Instant? = null,
  /** The end of the window, which is not in it. */
  val to: Instant? = null,
  val dismissible: Boolean = true,
  /** False, the default: a tap that follows the promo puts it away. True: it stays until bought. */
  val keepAfterTap: Boolean = false,
)

/** A promo's id, written as a plain string on the wire and on the device. */
@JvmInline
@Serializable
value class PromoId(
  val value: String,
)

/** An experiment's arm the server put this install in. Only reported: the app does no bucketing. */
@Immutable
@Serializable
data class Assignment(
  val key: String,
  val variant: String,
)
