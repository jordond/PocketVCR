package com.pocketvcr.feature.config.data

import com.pocketvcr.core.domain.config.Assignment
import com.pocketvcr.core.domain.config.ConfigTag
import com.pocketvcr.core.domain.config.PlacementConfig
import com.pocketvcr.core.domain.config.Promo
import com.pocketvcr.core.domain.config.PromoId
import com.pocketvcr.core.domain.config.RemoteConfig
import com.pocketvcr.core.domain.config.StoreDisplay
import com.pocketvcr.core.domain.config.StoreDisplayState
import com.pocketvcr.core.platform.store.JsonOkioSerializer
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.KSerializer
import okio.Buffer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant

private val Kept =
  RemoteConfig(
    schema = 1,
    store =
      StoreDisplay(
        placements = mapOf("shelf_button" to PlacementConfig(style = "foot"), "copy_ready" to PlacementConfig(false)),
        promos =
          listOf(
            Promo(
              id = PromoId("horror-launch"),
              target = "pack:HorrorSleeves",
              placements = listOf("shelf_flyer", "shelf_button"),
              tag = "new",
              from = Instant.parse("2026-12-01T00:00:00Z"),
              to = Instant.parse("2026-12-15T00:00:00Z"),
              keepAfterTap = true,
            ),
            Promo(PromoId("own-after-copy"), "own_the_store", listOf("copy_ready"), audience = "member"),
          ),
        featured = listOf("pack:Camcorder", "bundle:sleeves"),
      ),
    experiments = listOf(Assignment("shelf_button_style", "foot")),
  )

/** What the device keeps comes back as it was written, through the store's own JSON. */
class StoredDisplayRoundTripTest {
  private suspend fun <T> roundTrip(
    serializer: KSerializer<T>,
    default: T,
    value: T,
  ): T {
    val json = JsonOkioSerializer(serializer, default)
    val buffer = Buffer()
    json.writeTo(value, buffer)
    return json.readFrom(buffer)
  }

  @Test
  fun remoteConfig_writtenAndRead_isTheSame() =
    runTest {
      assertEquals(Kept, roundTrip(RemoteConfig.serializer(), RemoteConfig(), Kept))
    }

  @Test
  fun storedConfig_writtenAndRead_isTheSame() =
    runTest {
      val stored =
        StoredConfig(
          document = Kept,
          tag = ConfigTag("\"869fd811\""),
          lastSyncedAt = Instant.parse("2026-11-21T09:05:30.250Z"),
          raw = """{"schema":1,"store":{"promos":[{"id":"horror-launch","note":"a key this release drops"}]}}""",
        )

      assertEquals(stored, roundTrip(StoredConfig.serializer(), StoredConfig(), stored))
    }

  @Test
  fun storedConfig_ofAnOlderShape_readsAsTheDefault() =
    runTest {
      val json = JsonOkioSerializer(StoredConfig.serializer(), StoredConfig())
      val buffer = Buffer().writeUtf8("""{"schema":1,"store":{"promos":[]},"experiments":[]}""")

      assertEquals(StoredConfig(), json.readFrom(buffer))
    }

  @Test
  fun storeDisplayState_writtenAndRead_isTheSame() =
    runTest {
      val state =
        StoreDisplayState(dismissed = setOf(PromoId("horror-launch")), seen = setOf(PromoId("a"), PromoId("b")))

      assertEquals(state, roundTrip(StoreDisplayState.serializer(), StoreDisplayState(), state))
    }
}
