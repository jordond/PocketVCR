package com.pocketvcr.core.platform.media.metadata

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Instant

class RecordedDateParsingTest {
  @Test
  fun parseRecordedDate_compactUtcWithMillis_isThatInstant() {
    assertEquals(Instant.parse("2023-05-17T14:03:09Z"), parseRecordedDate("20230517T140309.000Z"))
  }

  @Test
  fun parseRecordedDate_compactWithoutFraction_isThatInstant() {
    assertEquals(Instant.parse("2023-05-17T14:03:09Z"), parseRecordedDate("20230517T140309Z"))
  }

  @Test
  fun parseRecordedDate_spacedDay_isMiddayUtc() {
    assertEquals(Instant.parse("2021-12-31T12:00:00Z"), parseRecordedDate("2021 12 31"))
  }

  @Test
  fun parseRecordedDate_quickTimeEpoch_isUnknown() {
    assertNull(parseRecordedDate("19040101T000000.000Z"))
    assertNull(parseRecordedDate("1904 01 01"))
  }

  @Test
  fun parseRecordedDate_nullBlankOrGarbage_isUnknown() {
    assertNull(parseRecordedDate(null))
    assertNull(parseRecordedDate(" "))
    assertNull(parseRecordedDate("last Tuesday"))
    assertNull(parseRecordedDate("20231345T250000.000Z"))
  }
}
