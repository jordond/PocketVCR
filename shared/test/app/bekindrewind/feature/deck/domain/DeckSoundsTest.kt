package app.bekindrewind.feature.deck.domain

import app.bekindrewind.core.domain.deck.DeckEvent
import app.bekindrewind.core.domain.deck.Direction
import app.bekindrewind.core.platform.media.MediaError
import app.bekindrewind.core.platform.sound.DeckLoop
import app.bekindrewind.core.platform.sound.DeckSound
import kotlin.test.Test
import kotlin.test.assertEquals

class DeckSoundsTest {
  @Test
  fun soundCue_everyEvent_matchesTheTable() {
    val table =
      mapOf(
        DeckEvent.Inserted to SoundCue.Play(listOf(DeckSound.CassetteInsert)),
        DeckEvent.Seated to SoundCue.Play(listOf(DeckSound.LoadingMotor, DeckSound.DrumSpinUp)),
        DeckEvent.Threaded to SoundCue.None,
        DeckEvent.PlayEngaged to SoundCue.Play(listOf(DeckSound.PlayEngage)),
        DeckEvent.Paused to SoundCue.Play(listOf(DeckSound.PauseClick)),
        DeckEvent.FrameStepped to SoundCue.Play(listOf(DeckSound.PauseClick)),
        DeckEvent.SearchStarted(Direction.Forward) to SoundCue.StartLoop(DeckLoop.SearchMotor),
        DeckEvent.SearchEnded to SoundCue.StopLoop(DeckLoop.SearchMotor),
        DeckEvent.WindStarted(Direction.Backward) to SoundCue.StartLoop(DeckLoop.WindWhine),
        DeckEvent.WindEnded to SoundCue.StopLoop(DeckLoop.WindWhine),
        DeckEvent.Stopped to SoundCue.Play(listOf(DeckSound.StopClunk)),
        DeckEvent.TapeEnd to SoundCue.CutLoopsThenTapeEnd,
        DeckEvent.TapeStart to SoundCue.CutLoopsThenTapeEnd,
        DeckEvent.EjectStarted to SoundCue.Play(listOf(DeckSound.Eject)),
        DeckEvent.Ejected to SoundCue.None,
        DeckEvent.Failed(MediaError.Unreadable) to SoundCue.Silence,
      )

    assertEquals(table, table.keys.associateWith { it.soundCue() })
  }
}
