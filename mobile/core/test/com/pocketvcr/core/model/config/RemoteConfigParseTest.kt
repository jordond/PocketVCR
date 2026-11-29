package com.pocketvcr.core.model.config

import com.pocketvcr.core.model.membership.Standing
import com.pocketvcr.core.model.store.Pack
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.time.Instant

private val Example =
  """
  {
    "schema": 1,
    "store": {
      "placements": {
        "shelf_button": { "enabled": true, "style": "foot" },
        "shelf_flyer":  { "enabled": true },
        "copy_ready":   { "enabled": true },
        "store_top":    { "enabled": true }
      },
      "promos": [
        {
          "id": "horror-launch",
          "target": "pack:HorrorSleeves",
          "placements": ["shelf_flyer", "shelf_button"],
          "tag": "new",
          "audience": "anyone",
          "from": "2026-12-01T00:00:00Z",
          "to": "2026-12-15T00:00:00Z",
          "dismissible": true
        },
        {
          "id": "own-after-copy",
          "target": "own_the_store",
          "placements": ["copy_ready"],
          "tag": "none",
          "audience": "member"
        }
      ],
      "featured": ["pack:Camcorder", "bundle:sleeves"]
    },
    "experiments": [
      { "key": "shelf_button_style", "variant": "foot" }
    ]
  }
  """.trimIndent()

private val InWindow = Instant.parse("2026-12-05T00:00:00Z")

private fun facts(standing: Standing = Standing()) =
  DisplayFacts(
    storeOpen = true,
    standing = standing,
    stocked = Pack.entries.toSet(),
    now = InWindow,
    dismissed = emptySet(),
  )

class RemoteConfigParseTest {
  @Test
  fun parse_theExample_readsEveryField() {
    val config = read(Example)

    assertEquals(
      RemoteConfig(
        schema = 1,
        store =
          StoreDisplay(
            placements =
              mapOf(
                "shelf_button" to PlacementConfig(enabled = true, style = "foot"),
                "shelf_flyer" to PlacementConfig(),
                "copy_ready" to PlacementConfig(),
                "store_top" to PlacementConfig(),
              ),
            promos =
              listOf(
                Promo(
                  id = PromoId("horror-launch"),
                  target = "pack:HorrorSleeves",
                  placements = listOf("shelf_flyer", "shelf_button"),
                  tag = "new",
                  audience = "anyone",
                  from = Instant.parse("2026-12-01T00:00:00Z"),
                  to = Instant.parse("2026-12-15T00:00:00Z"),
                  dismissible = true,
                ),
                Promo(
                  id = PromoId("own-after-copy"),
                  target = "own_the_store",
                  placements = listOf("copy_ready"),
                  tag = "none",
                  audience = "member",
                ),
              ),
            featured = listOf("pack:Camcorder", "bundle:sleeves"),
          ),
        experiments = listOf(Assignment(ExperimentKey("shelf_button_style"), ExperimentVariant("foot"))),
      ),
      config,
    )
  }

  @Test
  fun parse_theExample_resolvesTheFlyerToThePack() {
    val shown = read(Example).store.shown(Placement.ShelfFlyer, facts())

    assertEquals(
      PlacementShown.Promoted(
        PromoId("horror-launch"),
        StoreTarget.OfPack(Pack.HorrorSleeves),
        PromoTag.New,
        dismissible = true,
      ),
      shown,
    )
  }

  @Test
  fun parse_anEmptyObject_isTheDefault() {
    assertEquals(RemoteConfig(), read("{}"))
  }

  @Test
  fun parse_unknownKeys_areSkipped() {
    val config =
      read(
        """{ "schema": 2, "later": { "a": 1 }, "store": { "shelf_sign": true, "promos": [] } }""",
      )

    assertEquals(RemoteConfig(schema = 2), config)
  }

  @Test
  fun parse_aNullWhereThereIsADefault_takesTheDefault() {
    val config = read("""{ "store": { "placements": { "shelf_flyer": { "enabled": null } } } }""")

    assertEquals(PlacementConfig(), config.store.placements["shelf_flyer"])
  }

  @Test
  fun parse_unknownPlacement_isSkipped() {
    val config =
      read(
        """
        { "store": {
          "placements": { "shelf_sign": { "enabled": false } },
          "promos": [{ "id": "sign", "target": "store", "placements": ["shelf_sign"], "tag": "new" }]
        } }
        """.trimIndent(),
      )

    Placement.entries.forEach { assertEquals(true, config.store.enabled(it)) }
    assertEquals(PlacementShown.BuiltIn(StoreTarget.Store), config.store.shown(Placement.ShelfButton, facts()))
  }

  @Test
  fun parse_unknownTarget_skipsThePromo() {
    val config = promos("""{ "id": "vhs", "target": "rental_card", "placements": ["shelf_flyer"] }""")

    assertEquals(null, config.store.shown(Placement.ShelfFlyer, facts()))
  }

  @Test
  fun parse_unknownTag_isNoTag() {
    val config = promos("""{ "id": "sale", "target": "card", "placements": ["shelf_flyer"], "tag": "half_off" }""")

    assertEquals(PromoTag.None, (config.store.shown(Placement.ShelfFlyer, facts()) as PlacementShown.Promoted).tag)
  }

  @Test
  fun parse_unknownStyle_isTheFoot() {
    val config = read("""{ "store": { "placements": { "shelf_button": { "style": "header" } } } }""")

    assertEquals(ShelfButtonStyle.Foot, config.store.shelfButtonStyle)
  }

  @Test
  fun parse_unknownAudience_dropsThePromo() {
    val config =
      promos(
        """{ "id": "vip", "target": "own_the_store", "placements": ["copy_ready"], "audience": "lapsed" }""",
        """{ "id": "next", "target": "pack:Hi8", "placements": ["copy_ready"] }""",
      )

    val shown = config.store.shown(Placement.CopyReady, facts())

    assertEquals(PromoId("next"), (shown as PlacementShown.Promoted).promo)
  }

  @Test
  fun parse_notAJsonObject_isUnreadable() {
    listOf("""{ "store": { "promos": [ """, "not json", "[]", "5", "null", "\"store\"").forEach {
      assertNull(RemoteConfig.parse(it), it)
    }
  }

  @Test
  fun parse_aPromoWithNoId_isSkippedAndTheRestStands() {
    val config =
      read(
        """
        { "store": {
          "placements": { "shelf_flyer": { "enabled": false } },
          "promos": [{ "target": "card" }, { "id": "next", "target": "card" }]
        } }
        """.trimIndent(),
      )

    assertFalse(config.store.enabled(Placement.ShelfFlyer))
    assertEquals(listOf(PromoId("next")), config.store.promos.map { it.id })
  }

  @Test
  fun parse_aPromoWithAFieldOfTheWrongType_isSkipped() {
    val config =
      promos(
        """{ "id": "yes", "target": "card", "dismissible": "yes" }""",
        """{ "id": "soon", "target": "card", "from": "tomorrow" }""",
        """null""",
        """{ "id": "next", "target": "card" }""",
      )

    assertEquals(listOf(PromoId("next")), config.store.promos.map { it.id })
  }

  @Test
  fun parse_aPlacementOfTheWrongType_isSkipped() {
    val config =
      read(
        """
        { "store": { "placements": {
          "shelf_button": true,
          "copy_ready": { "enabled": "no" },
          "shelf_flyer": { "enabled": false }
        } } }
        """.trimIndent(),
      )

    assertEquals(mapOf("shelf_flyer" to PlacementConfig(enabled = false)), config.store.placements)
  }

  @Test
  fun parse_sectionsOfTheWrongType_readAsTheirDefaults() {
    assertEquals(RemoteConfig(), read("""{ "schema": "two", "store": [], "experiments": { "key": "a" } }"""))
    assertEquals(
      StoreDisplay(featured = listOf("card")),
      read("""{ "store": { "placements": [], "promos": {}, "featured": [1, "card", null] } }""").store,
    )
    assertEquals(
      listOf(Assignment(ExperimentKey("a"), ExperimentVariant("b"))),
      read("""{ "experiments": [{ "key": 1 }, { "key": "a", "variant": "b" }] }""").experiments,
    )
  }

  @Test
  fun parse_aDisabledPlacement_isOff() {
    val config = read("""{ "store": { "placements": { "copy_ready": { "enabled": false } } } }""")

    assertFalse(config.store.enabled(Placement.CopyReady))
  }

  private fun read(text: String) = assertNotNull(RemoteConfig.parse(text), text)

  private fun promos(vararg promos: String) = read("""{ "store": { "promos": [${promos.joinToString()}] } }""")
}
