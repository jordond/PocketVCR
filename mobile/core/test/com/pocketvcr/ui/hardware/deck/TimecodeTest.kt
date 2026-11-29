package com.pocketvcr.ui.hardware.deck

import com.pocketvcr.ui.copy.timecodeFrame
import com.pocketvcr.ui.copy.toTimecode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

class TimecodeTest {
  @Test
  fun toTimecode_ofACounter_padsTheHoursAndAddsTheFrame() {
    assertEquals("00:01:24:12", "0:01:24".toTimecode(12))
    assertEquals("01:00:00:00", "1:00:00".toTimecode(0))
    assertEquals("00:00:09:05", "0:00:09".toTimecode(5))
  }

  @Test
  fun toTimecode_ofAnEmptyCounter_isDashesInEveryPlace() {
    assertEquals("--:--:--:--", "-:--:--".toTimecode(7))
  }

  @Test
  fun toTimecode_ofWhatIsNotACounter_isLeftAsItIs() {
    assertEquals("TAPE IN", "TAPE IN".toTimecode(3))
    assertEquals("EJECT", "EJECT".toTimecode(3))
    assertEquals("", "".toTimecode(3))
    assertEquals("1:24", "1:24".toTimecode(3))
  }

  @Test
  fun timecodeFrame_isThePartOfASecondIn30ths() {
    val runtime = 10.seconds

    assertEquals(0, timecodeFrame(played = 0f, runtime = runtime))
    assertEquals(15, timecodeFrame(played = 0.25f, runtime = runtime))
    assertEquals(0, timecodeFrame(played = 0.5f, runtime = runtime))
    assertEquals(27, timecodeFrame(played = 0.49f, runtime = runtime))
  }

  @Test
  fun timecodeFrame_staysInsideItsSecond() {
    assertEquals(0, timecodeFrame(played = 1f, runtime = 5.minutes))
    assertEquals(0, timecodeFrame(played = 2f, runtime = 5.minutes))
    assertEquals(0, timecodeFrame(played = 0.7f, runtime = Duration.ZERO))
  }
}
