package com.pocketvcr.core.domain.deck

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.data.tape.FakeTapeRepository
import com.pocketvcr.core.data.tape.addVideo
import com.pocketvcr.core.domain.tape.play.DefaultSettleFrame
import com.pocketvcr.core.domain.tape.play.ResolvePlayback
import com.pocketvcr.core.model.deck.InsertOutcome
import com.pocketvcr.core.model.deck.InsertStep
import com.pocketvcr.core.model.look.PictureRatio
import com.pocketvcr.core.model.look.TapeSpeed
import com.pocketvcr.core.model.look.VhsLook
import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.tape.NewPart
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.add.TapeReuse
import com.pocketvcr.core.model.tape.play.PartToPlay
import com.pocketvcr.core.model.tape.play.PlayWait
import com.pocketvcr.core.model.tape.play.PlaybackOutcome
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.media.FakeVideoProber
import com.pocketvcr.core.platform.video.FakeVideoDownloads
import com.pocketvcr.testing.playable
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

class DefaultInsertTapeTest {
  private val repository = FakeTapeRepository()
  private val deck = FakeDeck()
  private val steps = mutableListOf<InsertStep>()

  // Answers with [answer] once it has told the waits in [waits], and runs [meanwhile] while it sources.
  private class ScriptedResolvePlayback(
    val answer: (Tape) -> PlaybackOutcome,
    val waits: List<PlayWait?> = emptyList(),
    val meanwhile: () -> Unit = {},
  ) : ResolvePlayback {
    override suspend fun invoke(
      tape: Tape,
      wait: (PlayWait?) -> Unit,
    ): PlaybackOutcome {
      waits.forEach(wait)
      meanwhile()
      return answer(tape)
    }
  }

  private fun TestScope.insertTape(resolve: ResolvePlayback) =
    DefaultInsertTape(
      repository = repository,
      resolvePlayback = resolve,
      settleFrame =
        DefaultSettleFrame(
          repository,
          FakeVideoProber(playable(Length)),
          FakeVideoDownloads(),
        ),
      appScope = backgroundScope,
    )

  private fun allOf(tape: Tape) =
    PlaybackOutcome.Ready(
      parts = tape.parts.map(PartToPlay::original),
      gone = emptySet(),
      unplayed = emptySet(),
      outside = emptySet(),
      probed = tape.parts.associate { it.id to Length },
      sizes = emptyMap(),
    )

  private suspend fun tapeOf(vararg videos: VideoRef): Tape {
    val tape = repository.addVideo(videos.first(), Length)
    repository.addParts(tape.id, videos.drop(1).map { NewPart(it, Length, null) })
    return repository.current.single()
  }

  @Test
  fun invoke_ready_insertsWhatPlaysAndSaysSo() =
    runTest {
      val tape = tapeOf(A, B)

      val sourced = allOf(tape)

      val result =
        insertTape(
          ScriptedResolvePlayback({ sourced }),
        )(tape, deck, startAt = null, look = { VhsLook() }, step = steps::add)

      assertEquals(InsertOutcome.Inserted, result)
      assertEquals(listOf(A, B), deck.inserted)
      assertEquals(listOf(0), deck.startedAt)
      assertEquals(listOf(InsertStep.Resolved(sourced), InsertStep.Framed(tape.frame)), steps)
    }

  @Test
  fun invoke_startAtAVideoThatPlays_startsTheDeckThere() =
    runTest {
      val tape = tapeOf(A, B)

      insertTape(ScriptedResolvePlayback(::allOf))(tape, deck, startAt = tape.parts[1].id, look = {
        VhsLook()
      }, step = steps::add)

      assertEquals(listOf(1), deck.startedAt)
    }

  @Test
  fun invoke_startAtAVideoThatDoesNotPlay_startsTheDeckAtTheFirst() =
    runTest {
      val tape = tapeOf(A, B)

      insertTape(ScriptedResolvePlayback(::allOf))(tape, deck, startAt = PartId("elsewhere"), look = {
        VhsLook()
      }, step = steps::add)

      assertEquals(listOf(0), deck.startedAt)
    }

  @Test
  fun invoke_provisionalFrame_storesTheSizesAndInsertsInTheFirstVideosShape() =
    runTest {
      val tape = repository.add(NewPart(A, Length, null), frame = null, reuse = TapeReuse.Reuse)
      val upright = IntSize(1080, 1920)
      val resolve = ScriptedResolvePlayback({ allOf(it).copy(sizes = mapOf(it.parts.single().id to upright)) })

      insertTape(resolve)(tape, deck, startAt = null, look = { VhsLook() }, step = steps::add)

      assertEquals(
        upright,
        repository.current
          .single()
          .parts
          .single()
          .displaySize,
      )
      assertEquals(PictureRatio(1080, 1920), deck.frame)
      assertEquals(InsertStep.Framed(PictureRatio(1080, 1920)), steps.last())
    }

  @Test
  fun invoke_lookChangedWhileSourcing_insertsTheLookAsItIsThen() =
    runTest {
      val tape = tapeOf(A)
      var look = VhsLook()
      val resolve = ScriptedResolvePlayback(::allOf, meanwhile = { look = look.copy(tapeSpeed = TapeSpeed.EP) })

      insertTape(resolve)(tape, deck, startAt = null, look = { look }, step = steps::add)

      assertEquals(TapeSpeed.EP, deck.look?.tapeSpeed)
    }

  @Test
  fun invoke_waits_areToldAsSteps() =
    runTest {
      val tape = tapeOf(A)
      val waits = listOf(PlayWait.Downloading(0.5f), null)

      insertTape(
        ScriptedResolvePlayback(::allOf, waits),
      )(tape, deck, startAt = null, look = { VhsLook() }, step = steps::add)

      assertEquals(waits.map { InsertStep.Waiting(it) }, steps.take(2))
    }

  @Test
  fun invoke_nothingPlays_failsAndLeavesTheDeckEmpty() =
    runTest {
      val tape = tapeOf(A)
      val resolve = ScriptedResolvePlayback({ PlaybackOutcome.Failed(MediaError.Unreadable) })

      val result = insertTape(resolve)(tape, deck, startAt = null, look = { VhsLook() }, step = steps::add)

      assertEquals(InsertOutcome.Failed(MediaError.Unreadable), result)
      assertEquals(0, deck.inserts)
      assertTrue(steps.isEmpty())
    }

  @Test
  fun invoke_copyInterrupted_endsQuietly() =
    runTest {
      val tape = tapeOf(A)
      val resolve = ScriptedResolvePlayback({ PlaybackOutcome.Failed(MediaError.Interrupted) })

      val result = insertTape(resolve)(tape, deck, startAt = null, look = { VhsLook() }, step = steps::add)

      assertEquals(InsertOutcome.Interrupted, result)
      assertEquals(0, deck.inserts)
    }

  @Test
  fun invoke_deckRefusesTheTape_failsWithTheDecksError() =
    runTest {
      val tape = tapeOf(A)
      deck.insertError = MediaError.Unreadable

      val result =
        insertTape(
          ScriptedResolvePlayback(::allOf),
        )(tape, deck, startAt = null, look = { VhsLook() }, step = steps::add)

      assertEquals(InsertOutcome.Failed(MediaError.Unreadable), result)
    }

  private companion object {
    val A: VideoRef = VideoRef.File("a.mp4")
    val B: VideoRef = VideoRef.File("b.mp4")
    val Length = 2.minutes
  }
}
