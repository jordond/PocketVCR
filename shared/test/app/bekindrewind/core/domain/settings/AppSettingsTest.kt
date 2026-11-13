package app.bekindrewind.core.domain.settings

import app.bekindrewind.core.domain.deck.DeckSettings
import app.bekindrewind.core.domain.look.PictureShape
import app.bekindrewind.core.domain.look.TapeSpeed
import app.bekindrewind.core.domain.look.VhsLook
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals

class AppSettingsTest {
  @Test
  fun defaults_matchTheDeckAndTheLookAsTheyWereBeforeSettings() {
    assertEquals(DeckSettings(), AppSettings().deck)
    assertEquals(VhsLook(), AppSettings().defaultLook())
  }

  @Test
  fun deck_carriesTheTwoSwitches() {
    val settings = AppSettings(autoPlay = false, autoRewind = false)

    assertEquals(DeckSettings(autoPlay = false, autoRewind = false), settings.deck)
  }

  @Test
  fun defaultLook_takesTapeSpeedWearAndTvGlassAndNothingElse() {
    val look = AppSettings(tapeSpeed = TapeSpeed.EP, wear = 0.8f, tvGlass = false).defaultLook(seed = 7)

    assertEquals(
      VhsLook(
        wear = 0.8f,
        tapeSpeed = TapeSpeed.EP,
        tvGlass = false,
        tracking = VhsLook.CenteredTracking,
        shape = PictureShape.Original,
        seed = 7,
      ),
      look,
    )
  }

  @Test
  fun defaultLook_withWearOutOfRange_keepsItInRange() {
    assertEquals(1f, AppSettings(wear = 4f).defaultLook().wear)
  }

  @Test
  fun json_writtenBeforeAPropertyExisted_readsWithItsDefault() {
    val stored = """{"autoPlay":false,"tapeSpeed":"LP"}"""

    val settings = Json.decodeFromString(AppSettings.serializer(), stored)

    assertEquals(AppSettings(autoPlay = false, tapeSpeed = TapeSpeed.LP), settings)
  }

  @Test
  fun json_withoutRecordedDatesRead_readsAsNotRead() {
    val settings = Json.decodeFromString(AppSettings.serializer(), """{"autoPlay":true}""")

    assertEquals(false, settings.recordedDatesRead)
  }

  @Test
  fun decode_storedWithoutDeckSounds_deckSoundsIsOn() {
    val settings = Json.decodeFromString(AppSettings.serializer(), """{"vibration":false}""")

    assertEquals(true, settings.deckSounds)
  }

  @Test
  fun introSeen_missingFromStoredJson_readsFalse() {
    val settings = Json.decodeFromString(AppSettings.serializer(), """{"autoPlay":true}""")

    assertEquals(false, settings.introSeen)
  }

  @Test
  fun osdAlwaysOn_missingFromStoredJson_readsFalse() {
    val settings = Json.decodeFromString(AppSettings.serializer(), """{"autoPlay":true}""")

    assertEquals(false, settings.osdAlwaysOn)
  }

  @Test
  fun json_roundTrips() {
    val settings =
      AppSettings(
        autoRewind = false,
        tapeSpeed = TapeSpeed.EP,
        wear = 0.25f,
        tvGlass = false,
        introSeen = true,
        deckSounds = false,
        osdAlwaysOn = true,
      )

    val read = Json.decodeFromString(AppSettings.serializer(), Json.encodeToString(AppSettings.serializer(), settings))

    assertEquals(settings, read)
  }
}
