package com.pocketvcr.core.platform.sound

import com.pocketvcr.core.domain.settings.SoundSet
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val LoopWait = 1_000L

@OptIn(ExperimentalCoroutinesApi::class)
class DefaultSoundEffectsTest {
  private val output = FakeAudioOutput()
  private var samples = FakeSoundSamples()

  private fun TestScope.effects() = DefaultSoundEffects(output, samples, backgroundScope, testScheduler.timeSource)

  private fun voiceOf(sound: DeckSound): FakeVoice = output.voices.single { it.clip === samples.clipOf(sound) }

  @Test
  fun play_beforePrepare_isDropped() =
    runTest {
      val effects = effects()

      effects.play(DeckSound.Eject)
      runCurrent()
      effects.prepare()
      runCurrent()

      assertTrue(output.voices.all { it.starts == 0 })
    }

  @Test
  fun prepare_calledTwice_createsEachVoiceOnce() =
    runTest {
      val effects = effects()

      effects.prepare()
      effects.prepare()

      assertEquals(DeckSound.entries.size, output.voices.size)
    }

  @Test
  fun play_afterPrepare_startsTheVoiceOfThatSound() =
    runTest {
      val effects = effects()
      effects.prepare()

      effects.play(DeckSound.PauseClick)
      runCurrent()

      assertEquals(1, voiceOf(DeckSound.PauseClick).starts)
      assertEquals(0, voiceOf(DeckSound.Eject).starts)
    }

  @Test
  fun play_sameSoundTwice_restartsItsVoice() =
    runTest {
      val effects = effects()
      effects.prepare()

      effects.play(DeckSound.StopClunk)
      effects.play(DeckSound.StopClunk)
      runCurrent()

      assertEquals(2, voiceOf(DeckSound.StopClunk).starts)
    }

  @Test
  fun prepare_sampleMissing_otherSoundsStillPlay() =
    runTest {
      samples = FakeSoundSamples(missing = setOf(DeckSound.Eject))
      val effects = effects()
      effects.prepare()

      effects.play(DeckSound.Eject)
      effects.play(DeckSound.PlayEngage)
      runCurrent()

      assertEquals(DeckSound.entries.size - 1, output.voices.size)
      assertEquals(1, voiceOf(DeckSound.PlayEngage).starts)
    }

  @Test
  fun startLoop_beforePrepare_isDropped() =
    runTest {
      val effects = effects()

      effects.startLoop(DeckLoop.SearchMotor)
      runCurrent()

      assertTrue(output.streams.isEmpty())
    }

  @Test
  fun startLoop_alreadyRunning_startsNoSecondStream() =
    runTest {
      val effects = effects()
      effects.prepare()

      effects.startLoop(DeckLoop.SearchMotor)
      effects.startLoop(DeckLoop.SearchMotor)
      runCurrent()

      assertEquals(1, output.streams.size)
    }

  @Test
  fun startLoop_afterTheLoopEnded_startsAgain() =
    runTest {
      val effects = effects()
      effects.prepare()
      effects.startLoop(DeckLoop.WindWhine)
      runCurrent()
      effects.stopLoop(DeckLoop.WindWhine)
      advanceTimeBy(LoopWait)
      runCurrent()

      effects.startLoop(DeckLoop.WindWhine)
      runCurrent()

      assertEquals(2, output.streams.size)
    }

  @Test
  fun stopLoop_notCut_finishesTheBodyPassThenPlaysTheEnd() =
    runTest {
      val effects = effects()
      effects.prepare()
      effects.startLoop(DeckLoop.SearchMotor)
      runCurrent()

      effects.stopLoop(DeckLoop.SearchMotor)
      advanceTimeBy(LoopWait)
      runCurrent()

      val stream = output.streams.single()
      assertContentEquals(FakeLoopEnd, stream.chunks.last())
      assertTrue(stream.completed)
    }

  @Test
  fun stopLoop_cut_stopsWithoutTheEndSegment() =
    runTest {
      val effects = effects()
      effects.prepare()
      effects.startLoop(DeckLoop.SearchMotor)
      runCurrent()

      effects.stopLoop(DeckLoop.SearchMotor, cut = true)
      advanceTimeBy(LoopWait)
      runCurrent()

      val stream = output.streams.single()
      assertTrue(stream.cancelled)
      assertTrue(stream.chunks.none { it.contentEquals(FakeLoopEnd) })
    }

  @Test
  fun silence_loopRunning_stopsLoopAndVoices() =
    runTest {
      val effects = effects()
      effects.prepare()
      effects.play(DeckSound.DrumSpinUp)
      effects.startLoop(DeckLoop.WindWhine)
      runCurrent()

      effects.silence()
      runCurrent()

      assertTrue(output.streams.single().cancelled)
      assertTrue(output.voices.all { it.stops == 1 })
    }

  @Test
  fun prepare_voiceCreationThrowsError_doesNotThrowAndOthersLoad() =
    runTest {
      output.failingClips += samples.clipOf(DeckSound.Eject)
      val effects = effects()

      effects.prepare()
      effects.play(DeckSound.PlayEngage)
      runCurrent()

      assertEquals(DeckSound.entries.size - 1, output.voices.size)
      assertEquals(1, voiceOf(DeckSound.PlayEngage).starts)
    }

  @Test
  fun startLoop_streamThrowsError_loopCanStartAgain() =
    runTest {
      output.streamFailures += FakeAudioError()
      val effects = effects()
      effects.prepare()
      effects.startLoop(DeckLoop.SearchMotor)
      runCurrent()

      effects.startLoop(DeckLoop.SearchMotor)
      runCurrent()

      assertEquals(2, output.streams.size)
    }

  @Test
  fun stopLoop_cutWhileEnding_letsTheEndClipFinish() =
    runTest {
      val effects = effects()
      effects.prepare()
      effects.startLoop(DeckLoop.WindWhine)
      runCurrent()

      effects.stopLoop(DeckLoop.WindWhine)
      effects.stopLoop(DeckLoop.WindWhine, cut = true)
      advanceTimeBy(LoopWait)
      runCurrent()

      val stream = output.streams.single()
      assertContentEquals(FakeLoopEnd, stream.chunks.last())
      assertTrue(stream.completed)
    }

  @Test
  fun startLoop_whileEnding_startsAFreshLoop() =
    runTest {
      val effects = effects()
      effects.prepare()
      effects.startLoop(DeckLoop.SearchMotor)
      runCurrent()
      effects.stopLoop(DeckLoop.SearchMotor)

      effects.startLoop(DeckLoop.SearchMotor)
      runCurrent()

      assertEquals(2, output.streams.size)
      assertTrue(output.streams.first().cancelled)
    }

  @Test
  fun silence_beforeQueuedPlayRuns_playIsDropped() =
    runTest {
      val effects = effects()
      effects.prepare()

      effects.play(DeckSound.PauseClick)
      effects.silence()
      runCurrent()

      assertEquals(0, voiceOf(DeckSound.PauseClick).starts)
    }

  @Test
  fun prepare_nothingLoads_aLaterPrepareTriesAgain() =
    runTest {
      samples = FakeSoundSamples(missing = DeckSound.entries.toSet(), loopsMissing = true)
      val effects = effects()
      effects.prepare()
      samples.missing = emptySet()
      samples.loopsMissing = false

      effects.prepare()

      assertEquals(DeckSound.entries.size, output.voices.size)
    }

  @Test
  fun prepare_withNoSetChosen_loadsTheRentals() =
    runTest {
      effects().prepare()

      assertEquals(setOf(SoundSet.Rental), samples.read.toSet())
    }

  @Test
  fun use_beforePrepare_loadsOnlyThatSet() =
    runTest {
      val effects = effects()

      effects.use(SoundSet.Camcorder)
      assertTrue(samples.read.isEmpty())
      effects.prepare()

      assertEquals(setOf(SoundSet.Camcorder), samples.read.toSet())
    }

  @Test
  fun use_anotherSetAfterPrepare_loadsItAndPlaysItsVoices() =
    runTest {
      val effects = effects()
      effects.prepare()
      val before = output.voices.toList()

      effects.use(SoundSet.EditBay)
      effects.play(DeckSound.Eject)
      runCurrent()

      assertEquals(SoundSet.EditBay, samples.read.last())
      assertEquals(DeckSound.entries.size * 2, output.voices.size)
      assertTrue(before.all { it.starts == 0 })
      assertEquals(1, output.voices.drop(before.size).sumOf { it.starts })
    }

  @Test
  fun use_theSetInUse_loadsNothingMore() =
    runTest {
      val effects = effects()
      effects.prepare()
      val read = samples.read.size

      effects.use(SoundSet.Rental)

      assertEquals(read, samples.read.size)
    }

  @Test
  fun audition_ofALoop_playsItsStartItsBodyAFewTimesAndItsEnd() =
    runTest {
      val effects = effects()

      effects.audition(SoundSet.Combo, SoundSample.Wind)
      runCurrent()

      val voice = output.voices.single()
      assertEquals(1, voice.starts)
      assertEquals(FakeLoopStart.size + FakeLoopBody.size * 3 + FakeLoopEnd.size, voice.clip.samples.size)
      assertEquals(setOf(SoundSet.Combo), samples.read.toSet())
    }

  @Test
  fun audition_ofASecondSample_stopsTheFirst() =
    runTest {
      val effects = effects()

      effects.audition(SoundSet.Combo, SoundSample.TapeIn)
      runCurrent()
      effects.audition(SoundSet.Combo, SoundSample.Eject)
      runCurrent()

      assertEquals(listOf(1, 0), output.voices.map { it.stops })
      assertEquals(listOf(1, 1), output.voices.map { it.starts })
    }
}
