package com.pocketvcr.core.domain.config

import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals

/** A [PromoId] is a plain string on the wire and on the device, as the ids were before it had a type. */
class PromoIdJsonTest {
  @Test
  fun promo_encoded_writesItsIdAsAString() {
    val written = Json.encodeToString(Promo.serializer(), Promo(PromoId("horror-launch"), "card"))

    assertEquals("""{"id":"horror-launch","target":"card"}""", written)
  }

  @Test
  fun storeDisplayState_writtenBeforeTheType_readsTheSameIds() {
    val text = """{"dismissed":["horror"],"seen":["hi8","card"]}"""

    val state = Json.decodeFromString(StoreDisplayState.serializer(), text)

    assertEquals(StoreDisplayState(setOf(PromoId("horror")), setOf(PromoId("hi8"), PromoId("card"))), state)
    assertEquals(text, Json.encodeToString(StoreDisplayState.serializer(), state))
  }
}
