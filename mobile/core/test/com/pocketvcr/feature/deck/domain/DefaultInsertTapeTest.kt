package com.pocketvcr.feature.deck.domain

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.domain.deck.FakeDeck
import com.pocketvcr.core.domain.deck.InsertResult
import com.pocketvcr.core.domain.deck.InsertStep
import com.pocketvcr.core.domain.look.PictureRatio
import com.pocketvcr.core.domain.look.TapeSpeed
import com.pocketvcr.core.domain.look.VhsLook
import com.pocketvcr.core.domain.media.MediaError
import com.pocketvcr.core.domain.tape.FakeTapeRepository
import com.pocketvcr.core.domain.tape.NewPart
import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.core.domain.tape.PartToPlay
import com.pocketvcr.core.domain.tape.PlayWait
import com.pocketvcr.core.domain.tape.SourceParts
import com.pocketvcr.core.domain.tape.SourcedTape
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.TapeReuse
import com.pocketvcr.core.domain.tape.VideoInfo
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.domain.tape.addVideo
import com.pocketvcr.core.platform.files.FakeVideoDownloads
import com.pocketvcr.core.platform.media.FakeVideoProber
import com.pocketvcr.core.platform.media.ProbeOutcome
import com.pocketvcr.feature.library.domain.DefaultSettleFrame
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

  /** Answers with [answer] once it has told the waits in [waits], and runs [meanwhile] while it sources. */
  private class ScriptedSourceParts(
    val answer: (Tape) -> SourcedTape,
    val waits: List<PlayWait?> = emptyList(),
    val meanwhile: () -> Unit = {},
  ) : SourceParts {
    override suspend fun invoke(
      tape: Tape,
      wait: (PlayWait?) -> Unit,
    ): SourcedTape {
      waits.forEach(wait)
      meanwhile()
      return answer(tape)
    }
  }

  private fun TestScope.insertTape(sources: SourceParts) =
    DefaultInsertTape(
      repository = repository,
      sources = sources,
      settleFrame =
        DefaultSettleFrame(
          repository,
          FakeVideoProber(ProbeOutcome.Playable(VideoInfo(Length, IntSize(1920, 1080), 30f))),
          FakeVideoDownloads(),
        ),
      appScope = backgroundScope,
    )

  private fun allOf(tape: Tape) =
    SourcedTape.Ready(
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
          ScriptedSourceParts({ sourced }),
        )(tape, deck, startAt = null, look = { VhsLook() }, step = steps::add)

      assertEquals(InsertResult.Inserted, result)
      assertEquals(listOf(A, B), deck.inserted)
      assertEquals(listOf(0), deck.startedAt)
      assertEquals(listOf(InsertStep.Sourced(sourced), InsertStep.Framed(tape.frame)), steps)
    }

  @Test
  fun invoke_startAtAVideoThatPlays_startsTheDeckThere() =
    runTest {
      val tape = tapeOf(A, B)

      insertTape(ScriptedSourceParts(::allOf))(tape, deck, startAt = tape.parts[1].id, look = {
        VhsLook()
      }, step = steps::add)

      assertEquals(listOf(1), deck.startedAt)
    }

  @Test
  fun invoke_startAtAVideoThatDoesNotPlay_startsTheDeckAtTheFirst() =
    runTest {
      val tape = tapeOf(A, B)

      insertTape(ScriptedSourceParts(::allOf))(tape, deck, startAt = PartId("elsewhere"), look = {
        VhsLook()
      }, step = steps::add)

      assertEquals(listOf(0), deck.startedAt)
    }

  @Test
  fun invoke_provisionalFrame_storesTheSizesAndInsertsInTheFirstVideosShape() =
    runTest {
      val tape = repository.add(NewPart(A, Length, null), frame = null, reuse = TapeReuse.Reuse)
      val upright = IntSize(1080, 1920)
      val sources = ScriptedSourceParts({ allOf(it).copy(sizes = mapOf(it.parts.single().id to upright)) })

      insertTape(sources)(tape, deck, startAt = null, look = { VhsLook() }, step = steps::add)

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
      val sources = ScriptedSourceParts(::allOf, meanwhile = { look = look.copy(tapeSpeed = TapeSpeed.EP) })

      insertTape(sources)(tape, deck, startAt = null, look = { look }, step = steps::add)

      assertEquals(TapeSpeed.EP, deck.look?.tapeSpeed)
    }

  @Test
  fun invoke_waits_areToldAsSteps() =
    runTest {
      val tape = tapeOf(A)
      val waits = listOf(PlayWait.Downloading(0.5f), null)

      insertTape(
        ScriptedSourceParts(::allOf, waits),
      )(tape, deck, startAt = null, look = { VhsLook() }, step = steps::add)

      assertEquals(waits.map { InsertStep.Waiting(it) }, steps.take(2))
    }

  @Test
  fun invoke_nothingPlays_failsAndLeavesTheDeckEmpty() =
    runTest {
      val tape = tapeOf(A)
      val sources = ScriptedSourceParts({ SourcedTape.Failed(MediaError.Unreadable) })

      val result = insertTape(sources)(tape, deck, startAt = null, look = { VhsLook() }, step = steps::add)

      assertEquals(InsertResult.Failed(MediaError.Unreadable), result)
      assertEquals(0, deck.inserts)
      assertTrue(steps.isEmpty())
    }

  @Test
  fun invoke_copyInterrupted_endsQuietly() =
    runTest {
      val tape = tapeOf(A)
      val sources = ScriptedSourceParts({ SourcedTape.Failed(MediaError.Interrupted) })

      val result = insertTape(sources)(tape, deck, startAt = null, look = { VhsLook() }, step = steps::add)

      assertEquals(InsertResult.Interrupted, result)
      assertEquals(0, deck.inserts)
    }

  @Test
  fun invoke_deckRefusesTheTape_failsWithTheDecksError() =
    runTest {
      val tape = tapeOf(A)
      deck.insertError = MediaError.Unreadable

      val result =
        insertTape(ScriptedSourceParts(::allOf))(tape, deck, startAt = null, look = { VhsLook() }, step = steps::add)

      assertEquals(InsertResult.Failed(MediaError.Unreadable), result)
    }

  private companion object {
    val A: VideoRef = VideoRef.File("a.mp4")
    val B: VideoRef = VideoRef.File("b.mp4")
    val Length = 2.minutes
  }
}
