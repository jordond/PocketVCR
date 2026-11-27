package com.pocketvcr.feature.library.domain

import com.pocketvcr.core.domain.tape.AddTapeOutcome
import com.pocketvcr.core.domain.tape.FakeAddTape
import com.pocketvcr.core.domain.tape.FakeShelfNotices
import com.pocketvcr.core.domain.tape.FakeTapeRepository
import com.pocketvcr.core.domain.tape.PrepareProgress
import com.pocketvcr.core.domain.tape.ShelfNotice
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.domain.tape.addVideo
import com.pocketvcr.feature.library.ui.grid.ScriptedPrepareParts
import com.pocketvcr.feature.library.ui.grid.StoringAddTape
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

class DefaultShelveVideoTest {
  private val video = VideoRef.Uri("content://picked/1")
  private val repository = FakeTapeRepository()
  private val prepare = ScriptedPrepareParts(repository)
  private val notices = FakeShelfNotices()

  private fun TestScope.shelve(outcome: (VideoRef) -> AddTapeOutcome): DefaultShelveVideo =
    DefaultShelveVideo(
      FakeAddTape(outcome),
      prepare,
      notices,
      backgroundScope,
      tapeCounter(repository, backgroundScope),
    )

  private fun TestScope.storing(): DefaultShelveVideo =
    DefaultShelveVideo(
      StoringAddTape(repository),
      prepare,
      notices,
      backgroundScope,
      tapeCounter(repository, backgroundScope),
    )

  @Test
  fun picked_videoThatIsStored_startsMakingItReadyAtOnce() =
    runTest {
      val outcome = storing()(video)

      val added = assertIs<AddTapeOutcome.Added>(outcome)
      assertEquals(listOf<TapeId?>(null), prepare.added)
      assertEquals(listOf(added.tape.id), prepare.current.value.map { it.tape })
      assertEquals(listOf(PrepareProgress.Waiting), prepare.current.value.map { it.progress })
    }

  @Test
  fun picked_videoThatIsATapeAlready_queuesNothing() =
    runTest {
      val tape = repository.addVideo(video, 1.minutes)

      val outcome = shelve { AddTapeOutcome.Existing(tape) }(video)

      assertEquals(AddTapeOutcome.Existing(tape), outcome)
      assertNull(prepare.batch)
    }

  @Test
  fun picked_videoThatCannotBeRead_queuesNothingAndSaysSo() =
    runTest {
      val outcome = shelve { AddTapeOutcome.Unreadable }(video)

      assertEquals(AddTapeOutcome.Unreadable, outcome)
      assertNull(prepare.batch)
    }

  @Test
  fun preparing_copyFails_takesTheTapeOffAndTellsTheShelf() =
    runTest {
      storing()(video)

      prepare.finish(ready = emptyList(), failed = prepare.partsOf())
      runCurrent()

      assertTrue(repository.tapes.first().isEmpty())
      assertEquals(listOf(ShelfNotice.VideoCouldNotBePlayed), notices.posted)
    }

  @Test
  fun preparing_copyIsMade_saysNothing() =
    runTest {
      storing()(video)

      prepare.finish()
      runCurrent()

      assertEquals(1, repository.tapes.first().size)
      assertTrue(notices.posted.isEmpty())
    }
}
