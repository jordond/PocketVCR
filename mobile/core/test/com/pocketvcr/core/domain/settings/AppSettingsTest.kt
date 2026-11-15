package com.pocketvcr.core.domain.settings

import com.pocketvcr.core.domain.deck.DeckSettings
import com.pocketvcr.core.domain.look.PictureShape
import com.pocketvcr.core.domain.look.TapeSpeed
import com.pocketvcr.core.domain.look.VhsLook
import com.pocketvcr.core.domain.store.Pack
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

  @Test
  fun sounds_matchingTheDeck_areTheDecksOwnWhereTheirPackIsOwned() {
    val settings = AppSettings(deckStyle = DeckStyle.Combo)

    assertEquals(SoundSet.Combo, settings.sounds { it == Pack.ComboSounds })
    assertEquals(SoundSet.Rental, settings.sounds { false })
  }

  @Test
  fun sounds_thatWereChosen_areTheOnesWhateverTheDeckAndAfterARefund() {
    val settings = AppSettings(deckStyle = DeckStyle.Combo, soundSet = SoundSet.EditBay)

    assertEquals(SoundSet.EditBay, settings.sounds { true })
    assertEquals(SoundSet.EditBay, settings.sounds { false })
  }

  @Test
  fun json_writtenBeforeDecksAndSounds_readsAsTheRentalMatchingTheDeck() {
    val settings = Json.decodeFromString(AppSettings.serializer(), """{"autoPlay":false}""")

    assertEquals(DeckStyle.Rental, settings.deckStyle)
    assertEquals(null, settings.soundSet)
  }
}
