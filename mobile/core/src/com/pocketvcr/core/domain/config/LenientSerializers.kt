package com.pocketvcr.core.domain.config

import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.JsonTransformingSerializer
import kotlinx.serialization.json.intOrNull

/*
 * A document's parts are read one by one, so that one this release cannot read (a promo with no
 * id, a value of the wrong type) is skipped and the rest stands (docs/api.md, "The contract").
 * Each writes as the plain serializer does, so the JSON on the device does not change.
 */

/** [element] read with this decoder's settings, or null when it is not one. */
private fun <T> Json.readOrNull(
  serializer: KSerializer<T>,
  element: JsonElement,
): T? =
  try {
    decodeFromJsonElement(serializer, element)
  } catch (_: IllegalArgumentException) {
    null
  }

/** A list whose items that cannot be read are skipped. Anything but a list reads as an empty one. */
internal abstract class SkippingListSerializer<T>(
  private val item: KSerializer<T>,
) : KSerializer<List<T>> {
  private val list = ListSerializer(item)

  override val descriptor: SerialDescriptor get() = list.descriptor

  override fun serialize(
    encoder: Encoder,
    value: List<T>,
  ) = list.serialize(encoder, value)

  override fun deserialize(decoder: Decoder): List<T> {
    if (decoder !is JsonDecoder) return list.deserialize(decoder)
    val items = decoder.decodeJsonElement() as? JsonArray ?: return emptyList()
    return items.mapNotNull { decoder.json.readOrNull(item, it) }
  }
}

/** A map whose entries that cannot be read are skipped. Anything but an object reads as an empty one. */
internal abstract class SkippingMapSerializer<T>(
  private val value: KSerializer<T>,
) : KSerializer<Map<String, T>> {
  private val map = MapSerializer(String.serializer(), value)

  override val descriptor: SerialDescriptor get() = map.descriptor

  override fun serialize(
    encoder: Encoder,
    value: Map<String, T>,
  ) = map.serialize(encoder, value)

  override fun deserialize(decoder: Decoder): Map<String, T> {
    if (decoder !is JsonDecoder) return map.deserialize(decoder)
    val entries = decoder.decodeJsonElement() as? JsonObject ?: return emptyMap()
    return buildMap {
      entries.forEach { (key, element) -> decoder.json.readOrNull(value, element)?.let { put(key, it) } }
    }
  }
}

internal object PromosSerializer : SkippingListSerializer<Promo>(Promo.serializer())

internal object AssignmentsSerializer : SkippingListSerializer<Assignment>(Assignment.serializer())

internal object TargetsSerializer : SkippingListSerializer<String>(String.serializer())

internal object PlacementsSerializer : SkippingMapSerializer<PlacementConfig>(PlacementConfig.serializer())

/** The schema this release writes, which a document's schema that is not a whole number reads as. */
internal const val CurrentSchema = 1

/** A schema that is not a whole number reads as [CurrentSchema]. */
internal object SchemaSerializer : JsonTransformingSerializer<Int>(Int.serializer()) {
  override fun transformDeserialize(element: JsonElement): JsonElement =
    element.takeIf { it is JsonPrimitive && !it.isString && it.intOrNull != null } ?: JsonPrimitive(CurrentSchema)
}

/** A store section that is not an object reads as an empty one, which is every default. */
internal object StoreDisplaySerializer : JsonTransformingSerializer<StoreDisplay>(StoreDisplay.serializer()) {
  override fun transformDeserialize(element: JsonElement): JsonElement =
    element as? JsonObject ?: JsonObject(emptyMap())
}
