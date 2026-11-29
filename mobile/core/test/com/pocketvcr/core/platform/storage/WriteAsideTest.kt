package com.pocketvcr.core.platform.storage

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class WriteAsideTest {
  private val steps = mutableListOf<String>()

  private suspend fun discard() {
    // Suspends, so a discard that ran cancellable would stop here when the caller is cancelled.
    yield()
    steps += "discard"
  }

  @Test
  fun writeAside_writtenAndPlaced_isTrueAndDiscardsNothing() =
    runTest {
      val placed =
        writeAside(
          write = { true.also { steps += "write" } },
          place = { true.also { steps += "place" } },
          discard = ::discard,
        )

      assertTrue(placed)
      assertEquals(listOf("write", "place"), steps)
    }

  @Test
  fun writeAside_notWhole_isFalseAndDiscardsWithoutPlacing() =
    runTest {
      val placed =
        writeAside(
          write = { false.also { steps += "write" } },
          place = { true.also { steps += "place" } },
          discard = ::discard,
        )

      assertFalse(placed)
      assertEquals(listOf("write", "discard"), steps)
    }

  @Test
  fun writeAside_notPlaced_isFalseAndDiscards() =
    runTest {
      val placed =
        writeAside(
          write = { true },
          place = { false.also { steps += "place" } },
          discard = ::discard,
        )

      assertFalse(placed)
      assertEquals(listOf("place", "discard"), steps)
    }

  @Test
  fun writeAside_writeThrows_discardsAndThrowsOn() =
    runTest {
      assertFailsWith<IllegalStateException> {
        writeAside(
          write = { error("The write failed.") },
          place = { true.also { steps += "place" } },
          discard = ::discard,
        )
      }

      assertEquals(listOf("discard"), steps)
    }

  @Test
  fun writeAside_placeThrows_discardsAndThrowsOn() =
    runTest {
      assertFailsWith<IllegalStateException> {
        writeAside(
          write = { true.also { steps += "write" } },
          place = { error("The move failed.") },
          discard = ::discard,
        )
      }

      assertEquals(listOf("write", "discard"), steps)
    }

  @Test
  fun writeAside_cancelledBeforePlace_discards() =
    runTest {
      val written = CompletableDeferred<Unit>()
      val job =
        launch {
          writeAside(
            write = {
              steps += "write"
              written.complete(Unit)
              true
            },
            place = {
              awaitCancellation()
            },
            discard = ::discard,
          )
        }
      written.await()
      runCurrent()

      job.cancelAndJoin()

      assertEquals(listOf("write", "discard"), steps)
    }

  @Test
  fun writeAside_cancelledMidWrite_stillDiscards() =
    runTest {
      val started = CompletableDeferred<Unit>()
      val job =
        launch {
          writeAside(
            write = {
              started.complete(Unit)
              awaitCancellation()
            },
            place = { true.also { steps += "place" } },
            discard = ::discard,
          )
        }
      started.await()
      runCurrent()

      job.cancelAndJoin()

      assertEquals(listOf("discard"), steps)
    }
}
