package app.bekindrewind.core.platform.sound

import kotlin.test.Test
import kotlin.test.assertNull
import kotlin.test.assertSame

class LoopSequencerTest {
  private val start = shortArrayOf(1)
  private val body = shortArrayOf(2)
  private val end = shortArrayOf(3)
  private val sequencer = LoopSequencer(start, body, end)

  @Test
  fun next_running_yieldsStartThenBodyRepeatedly() {
    assertSame(start, sequencer.next())
    assertSame(body, sequencer.next())
    assertSame(body, sequencer.next())
  }

  @Test
  fun next_stopRequestedMidBody_finishesThePassThenEnds() {
    sequencer.next()
    assertSame(body, sequencer.next())

    sequencer.requestStop()

    assertSame(end, sequencer.next())
    assertNull(sequencer.next())
  }

  @Test
  fun next_stopRequestedDuringStart_skipsTheBody() {
    assertSame(start, sequencer.next())

    sequencer.requestStop()

    assertSame(end, sequencer.next())
    assertNull(sequencer.next())
  }
}
