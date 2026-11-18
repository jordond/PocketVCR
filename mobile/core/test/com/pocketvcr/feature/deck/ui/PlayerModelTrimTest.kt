package com.pocketvcr.feature.deck.ui

import com.pocketvcr.core.domain.deck.DeckButton
import com.pocketvcr.core.domain.deck.FakeDeck.Call
import com.pocketvcr.core.domain.deck.Transport
import com.pocketvcr.core.domain.tape.FrameGrid
import com.pocketvcr.core.domain.tape.NewPart
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.domain.tape.addVideo
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

private val First = VideoRef.File("one.mp4")
private val Second = VideoRef.File("two.mp4")
private val Third = VideoRef.File("three.mp4")

/** "Trim" on a video of the player's list. */
@OptIn(ExperimentalCoroutinesApi::class)
class PlayerModelTrimTest : PlayerModelTestBase() {
  private suspend fun tapeOf(vararg videos: VideoRef): Tape {
    val tape = repository.addVideo(videos.first(), TapeLength)
    repository.addParts(tape.id, videos.drop(1).map { NewPart(it, TapeLength, null) })
    repository.current
      .single()
      .parts
      .forEach { repository.setReady(tape.id, it.id, true) }
    videos.forEach { copies.store(it, Playable.info) }
    return repository.current.single()
  }

  private fun TestScope.play(tape: Tape): PlayerModel =
    newModel().also {
      it.insert(tape.id)
      runCurrent()
    }

  @Test
  fun trim_playheadInThatVideo_ejectsThenOpensTheTrimScreenAtTheVideosTimeUnderIt() =
    test {
      val tape = tapeOf(First, Second)
      repository.setTrim(tape.id, tape.parts[1].id, from = 40.seconds, to = null)
      val model = play(repository.current.single())
      become(Transport.Paused)
      deck.update { it.copy(counter = TapeLength + 25.seconds) }
      player.moveTo(TapeLength + 25.seconds)
      runCurrent()

      model.trim(tape.parts[1].id)
      runCurrent()

      assertTrue(Call.Pressed(DeckButton.Eject) in deck.calls)
      assertEquals(
        listOf<PlayerModel.Event>(PlayerModel.Event.OpenTrim(tape.id, tape.parts[1].id, 65.seconds)),
        model.events.value.toList(),
      )
    }

  @Test
  fun trim_pausedBetweenTwoTicksOfTheCounter_opensAtThePlayersExactPlace() =
    test {
      val tape = tapeOf(First, Second)
      repository.setTrim(tape.id, tape.parts[1].id, from = 40.seconds, to = null)
      val model = play(repository.current.single())
      become(Transport.Paused)
      deck.update { it.copy(counter = TapeLength + 25.seconds) }
      player.moveTo(TapeLength + 25.seconds + 80.milliseconds)
      runCurrent()

      model.trim(tape.parts[1].id)
      runCurrent()

      assertEquals(
        listOf<PlayerModel.Event>(
          PlayerModel.Event.OpenTrim(tape.id, tape.parts[1].id, 65.seconds + 80.milliseconds),
        ),
        model.events.value.toList(),
      )
    }

  @Test
  fun trim_justAfterAMarkTheCounterHasNotReached_opensInTheVideoThePictureIsIn() =
    test {
      val tape = tapeOf(First, Second)
      repository.setTrim(tape.id, tape.parts[1].id, from = 40.seconds, to = null)
      val model = play(repository.current.single())
      become(Transport.Playing)
      deck.update { it.copy(counter = TapeLength - 70.milliseconds) }
      player.moveTo(TapeLength + 20.milliseconds)
      runCurrent()

      model.trim(tape.parts[1].id)
      runCurrent()

      assertEquals(
        listOf<PlayerModel.Event>(
          PlayerModel.Event.OpenTrim(tape.id, tape.parts[1].id, 40.seconds + 20.milliseconds),
        ),
        model.events.value.toList(),
      )
    }

  @Test
  fun trim_playerATickUnderTheMarkItWasWoundTo_opensAtTheVideosStartAndNeverBeforeIt() =
    test {
      val tape = tapeOf(First, Second)
      repository.setTrim(tape.id, tape.parts[1].id, from = 40.seconds, to = null)
      val model = play(repository.current.single())
      become(Transport.Paused)
      deck.update { it.copy(counter = TapeLength) }
      player.moveTo(TapeLength - 10.milliseconds)
      runCurrent()

      model.trim(tape.parts[1].id)
      runCurrent()

      assertEquals(
        listOf<PlayerModel.Event>(PlayerModel.Event.OpenTrim(tape.id, tape.parts[1].id, 40.seconds)),
        model.events.value.toList(),
      )
    }

  @Test
  fun trim_stoppedWithNoPicture_goesByTheCounter() =
    test {
      val tape = tapeOf(First, Second)
      val model = play(tape)
      deck.update { it.copy(counter = TapeLength + 5.seconds) }
      runCurrent()

      model.trim(tape.parts[1].id)
      runCurrent()

      assertEquals(
        listOf<PlayerModel.Event>(PlayerModel.Event.OpenTrim(tape.id, tape.parts[1].id, 5.seconds)),
        model.events.value.toList(),
      )
    }

  @Test
  fun trim_stoppedAtTheEndOfTheTape_opensTheLastVideoAtItsLastFrame() =
    test {
      val tape = tapeOf(First, Second)
      val model = play(tape)
      deck.update { it.copy(counter = TapeLength * 2) }
      runCurrent()

      model.trim(tape.parts[1].id)
      runCurrent()

      assertEquals(
        listOf<PlayerModel.Event>(PlayerModel.Event.OpenTrim(tape.id, tape.parts[1].id, TapeLength - FrameGrid.Frame)),
        model.events.value.toList(),
      )
    }

  @Test
  fun trim_pausedAtTheEndOfATrimmedLastVideo_opensAtTheLastFrameKept() =
    test {
      val tape = tapeOf(First, Second)
      repository.setTrim(tape.id, tape.parts[1].id, from = 40.seconds, to = 100.seconds)
      val model = play(repository.current.single())
      become(Transport.Paused)
      deck.update { it.copy(counter = TapeLength + 60.seconds) }
      player.moveTo(TapeLength + 60.seconds)
      runCurrent()

      model.trim(tape.parts[1].id)
      runCurrent()

      assertEquals(
        listOf<PlayerModel.Event>(PlayerModel.Event.OpenTrim(tape.id, tape.parts[1].id, 100.seconds - FrameGrid.Frame)),
        model.events.value.toList(),
      )
    }

  @Test
  fun trim_atTheEndOfTheTape_givesAnEarlierVideoNoPlace() =
    test {
      val tape = tapeOf(First, Second)
      val model = play(tape)
      deck.update { it.copy(counter = TapeLength * 2) }
      runCurrent()

      model.trim(tape.parts[0].id)
      runCurrent()

      assertEquals(
        listOf<PlayerModel.Event>(PlayerModel.Event.OpenTrim(tape.id, tape.parts[0].id, null)),
        model.events.value.toList(),
      )
    }

  @Test
  fun trim_withAGoneVideoBeforeThePlayhead_countsThePlaceFromTheVideosThatPlay() =
    test {
      access.gone = setOf(First)
      val tape = tapeOf(First, Second, Third)
      repository.setTrim(tape.id, tape.parts[2].id, from = 40.seconds, to = null)
      val model = play(repository.current.single())
      become(Transport.Paused)
      deck.update { it.copy(counter = TapeLength + 25.seconds) }
      player.moveTo(TapeLength + 25.seconds)
      runCurrent()

      model.trim(tape.parts[2].id)
      runCurrent()

      assertEquals(
        listOf<PlayerModel.Event>(PlayerModel.Event.OpenTrim(tape.id, tape.parts[2].id, 65.seconds)),
        model.events.value.toList(),
      )
    }

  @Test
  fun trim_playheadInAnotherVideo_tellsTheTrimScreenThereIsNoPlace() =
    test {
      val tape = tapeOf(First, Second)
      repository.setTrim(tape.id, tape.parts[1].id, from = 40.seconds, to = null)
      val model = play(repository.current.single())
      deck.update { it.copy(counter = 10.seconds) }
      runCurrent()

      model.trim(tape.parts[1].id)
      runCurrent()

      assertEquals(
        listOf<PlayerModel.Event>(PlayerModel.Event.OpenTrim(tape.id, tape.parts[1].id, null)),
        model.events.value.toList(),
      )
    }

  @Test
  fun trim_videoThatIsGone_hasNoTrim() =
    test {
      access.gone = setOf(Second)
      val tape = tapeOf(First, Second)
      val model = play(tape)

      model.trim(tape.parts[1].id)
      runCurrent()

      assertTrue(model.events.value.isEmpty())
      assertFalse(Call.Pressed(DeckButton.Eject) in deck.calls)
    }

  @Test
  fun trim_videoThatIsNotReady_hasNoTrim() =
    test {
      val tape = tapeOf(First, Second)
      repository.setReady(tape.id, tape.parts[1].id, false)
      val model = play(repository.current.single())

      model.trim(tape.parts[1].id)
      runCurrent()

      assertTrue(model.events.value.isEmpty())
    }

  @Test
  fun trim_closesTheListAndTheDeckIsNotLoadedAgain() =
    test {
      val tape = tapeOf(First, Second)
      val model = play(tape)
      model.list(true)

      model.trim(tape.parts[0].id)
      runCurrent()

      assertFalse(model.state.value.list.listed)
      assertEquals(1, deck.inserts)
    }
}
