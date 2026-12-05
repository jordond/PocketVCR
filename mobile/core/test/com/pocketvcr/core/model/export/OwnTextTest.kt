package com.pocketvcr.core.model.export

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.model.look.PictureRatio
import com.pocketvcr.core.model.settings.AppSettings
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.TapePart
import com.pocketvcr.core.model.tape.video.VideoRef
import dev.jordond.filmstrip.effects.filters.camcorder.OsdCorner
import dev.jordond.filmstrip.effects.filters.camcorder.OsdElement
import kotlinx.datetime.LocalDateTime
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

class OwnTextTest {
  private fun part(size: IntSize?) =
    TapePart(PartId("a"), VideoRef.File("/a.mp4"), 6.seconds, null, null, null, ready = true, displaySize = size)

  @Test
  fun clean_lowercaseAndSmartPunctuation_comeOutAsTheFontDrawsThem() {
    assertEquals("SUMMER '94", OwnTitle.clean("summer ’94"))
    assertEquals("A-B", OwnTitle.clean("a—b"))
    assertEquals("A-B", OwnTitle.clean("a–b"))
  }

  @Test
  fun clean_charactersTheFontLacks_areDropped() {
    assertEquals("CAF", OwnTitle.clean("café"))
    assertEquals("HI", OwnTitle.clean("hi 😀"))
    assertEquals("", OwnTitle.clean("東京"))
    assertEquals("WOW", OwnTitle.clean("wow!?"))
  }

  @Test
  fun clean_spaces_areMadeOneAndTrimmed() {
    assertEquals("A B", OwnTitle.clean("  a    b  "))
    assertEquals("", OwnTitle.clean(" "))
    assertEquals("", OwnTitle.clean(null))
  }

  @Test
  fun typing_keepsTheSpaceBeforeTheNextWord() {
    assertEquals("SUMMER ", OwnTitle.typing("summer "))
    assertEquals("SUMMER ", OwnTitle.typing("summer  "))
    assertEquals("A", OwnTitle.typing(" a"))
  }

  @Test
  fun everyKeptCharacter_buildsALabel() {
    OwnTitle.Drawable.forEach { OsdElement.Label("A$it", OsdCorner.TopLeft) }
    OsdElement.Label(OwnTitle.clean("summer '94 — l.a. 3:32 +1 / x"), OsdCorner.TopLeft)
  }

  @Test
  fun capacity_eachShape_fitsTheLineInTheSafeArea() {
    assertEquals(38, OwnTitle.capacity(16f / 9))
    assertEquals(29, OwnTitle.capacity(4f / 3))
    assertEquals(21, OwnTitle.capacity(1f))
    assertEquals(12, OwnTitle.capacity(9f / 16))
    assertEquals(0, OwnTitle.capacity(0.005f))
  }

  @Test
  fun fitted_cutsToCapacityAndDropsTheTrailingSpace() {
    assertEquals("ABCDEFGHIJK", OwnTitle.fitted("abcdefghijk lmnop", 9f / 16))
    assertNull(OwnTitle.fitted("!!!", 16f / 9))
    assertNull(OwnTitle.fitted("abc", 0.005f))
  }

  @Test
  fun narrowest_cutToAShape_isTheShape() {
    val parts = listOf(part(IntSize(1080, 1920)), part(IntSize(1080, 1920)))

    assertEquals(1f, OwnTitle.narrowest(parts, PictureRatio(1, 1)))
  }

  @Test
  fun narrowest_original_isTheNarrowestVideo() {
    val parts = listOf(part(IntSize(1920, 1080)), part(IntSize(1080, 1920)))

    assertEquals(1080f / 1920, OwnTitle.narrowest(parts, crop = null))
  }

  @Test
  fun narrowest_aSizeNotKnown_countsAsPortrait() {
    assertEquals(9f / 16, OwnTitle.narrowest(listOf(part(IntSize(1920, 1080)), part(null)), crop = null))
    assertEquals(9f / 16, OwnTitle.narrowest(emptyList(), crop = null))
  }

  @Test
  fun drawsNothing_noTitleAndNoDate() {
    assertTrue(OwnText().drawsNothing)
    assertTrue(OwnText(title = " !", at = LocalDateTime(1994, 6, 14, 15, 32), showsDate = false).drawsNothing)
    assertFalse(OwnText(title = "hi").drawsNothing)
    assertFalse(OwnText(at = LocalDateTime(1994, 6, 14, 15, 32)).drawsNothing)
  }

  @Test
  fun json_storedWithNothingInIt_readsAsNoText() {
    val settings = Json.decodeFromString(AppSettings.serializer(), """{"ownText":{}}""")

    assertEquals(OwnText(), settings.ownText)
    assertTrue(settings.ownText?.drawsNothing == true)
  }

  @Test
  fun json_roundTrips() {
    val settings = AppSettings(ownText = OwnText("SUMMER '94", LocalDateTime(1994, 6, 14, 15, 32), showsDate = false))

    val read = Json.decodeFromString(AppSettings.serializer(), Json.encodeToString(AppSettings.serializer(), settings))

    assertEquals(settings, read)
  }

  @Test
  fun step_wrapsWithinTheFieldAndCarriesNothing() {
    val at = LocalDateTime(1994, 12, 31, 23, 59)

    assertEquals(LocalDateTime(1994, 12, 31, 23, 0), at.step(ClockField.Minute, 1))
    assertEquals(LocalDateTime(1994, 12, 31, 0, 59), at.step(ClockField.Hour, 1))
    assertEquals(LocalDateTime(1994, 12, 1, 23, 59), at.step(ClockField.Day, 1))
    assertEquals(LocalDateTime(1994, 1, 31, 23, 59), at.step(ClockField.Month, 1))
    assertEquals(LocalDateTime(1994, 12, 31, 23, 58), at.step(ClockField.Minute, -1))
  }

  @Test
  fun step_dayIsCutToTheMonth() {
    assertEquals(LocalDateTime(1994, 2, 28, 0, 0), LocalDateTime(1994, 1, 31, 0, 0).step(ClockField.Month, 1))
    assertEquals(LocalDateTime(1995, 2, 28, 0, 0), LocalDateTime(1996, 2, 29, 0, 0).step(ClockField.Year, -1))
    assertEquals(LocalDateTime(1996, 2, 1, 0, 0), LocalDateTime(1996, 2, 29, 0, 0).step(ClockField.Day, 1))
  }

  @Test
  fun step_yearStopsAtTheEnds() {
    val first = LocalDateTime(OwnText.FirstYear, 1, 1, 0, 0)
    val last = LocalDateTime(OwnText.LastYear, 1, 1, 0, 0)

    assertEquals(first, first.step(ClockField.Year, -1))
    assertEquals(last, last.step(ClockField.Year, 1))
  }

  @Test
  fun step_half_flipsMorningAndAfternoonOnTheSameDay() {
    val evening = LocalDateTime(1994, 12, 31, 23, 30)
    val morning = LocalDateTime(1994, 12, 31, 11, 30)

    assertEquals(morning, evening.step(ClockField.Half, 1))
    assertEquals(morning, evening.step(ClockField.Half, -1))
    assertEquals(evening, morning.step(ClockField.Half, 1))
    assertEquals(LocalDateTime(1994, 12, 31, 12, 0), LocalDateTime(1994, 12, 31, 0, 0).step(ClockField.Half, 1))
    assertEquals(evening, evening.step(ClockField.Half, 2))
  }

  @Test
  fun step_decade_stopsAtTheEnds() {
    assertEquals(
      LocalDateTime(OwnText.FirstYear, 6, 14, 0, 0),
      LocalDateTime(1975, 6, 14, 0, 0).step(ClockField.Year, -10),
    )
    assertEquals(
      LocalDateTime(OwnText.LastYear, 6, 14, 0, 0),
      LocalDateTime(2095, 6, 14, 0, 0).step(ClockField.Year, 10),
    )
  }

  @Test
  fun step_decadeFromALeapDay_cutsToTheTwentyEighth() {
    assertEquals(LocalDateTime(2010, 2, 28, 0, 0), LocalDateTime(2000, 2, 29, 0, 0).step(ClockField.Year, 10))
  }
}
