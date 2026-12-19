package com.pocketvcr.core.platform.media.pictures

import com.pocketvcr.core.model.tape.TapeId
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LabelFilesTest {
  private val tape = TapeId("tape")
  private val present = mutableMapOf<String, String>()
  private var moveFails = false
  private var deleteFails = false
  private var listFails = false

  private val files =
    LabelFiles(
      exists = { it in present },
      delete = {
        yield()
        check(!deleteFails) { "The delete failed." }
        present -= it
      },
      move = { from, to ->
        check(!moveFails) { "The move failed." }
        present[to] = present.remove(from).orEmpty()
      },
      list = {
        check(!listFails) { "The list failed." }
        present.keys.toList()
      },
    )

  @Test
  fun replace_pictureWritten_isMovedOverTheOldOneAndLeavesNoAsideFile() =
    runTest {
      present["tape.jpg"] = "old"

      val placed =
        files.replace(tape) {
          present[it] = "new"
          true
        }

      assertTrue(placed)
      assertEquals(mapOf("tape.jpg" to "new"), present)
    }

  @Test
  fun replace_pictureCannotBeMade_keepsTheOldOneAndDeletesTheAsideFile() =
    runTest {
      present["tape.jpg"] = "old"

      val placed =
        files.replace(tape) {
          present[it] = "half"
          false
        }

      assertFalse(placed)
      assertEquals(mapOf("tape.jpg" to "old"), present)
    }

  @Test
  fun replace_moveFails_saysSoKeepsTheOldOneAndDeletesTheAsideFile() =
    runTest {
      present["tape.jpg"] = "old"
      moveFails = true

      val placed =
        files.replace(tape) {
          present[it] = "new"
          true
        }

      assertFalse(placed)
      assertEquals(mapOf("tape.jpg" to "old"), present)
    }

  @Test
  fun putBack_afterKeep_bringsTheOldOneBackOverTheNew() =
    runTest {
      present["tape.jpg"] = "old"
      files.keep(tape)
      assertFalse("tape.jpg" in present)
      present["tape.jpg"] = "new"

      files.putBack(tape)

      assertEquals(mapOf("tape.jpg" to "old"), present)
    }

  @Test
  fun putBack_withNoneKept_deletesTheOneThere() =
    runTest {
      present["tape.jpg"] = "new"

      files.putBack(tape)

      assertTrue(present.isEmpty())
    }

  @Test
  fun keep_thatCannotMove_deletesTheOldOne() =
    runTest {
      present["tape.jpg"] = "old"
      moveFails = true

      files.keep(tape)

      assertTrue(present.isEmpty())
    }

  @Test
  fun sweep_deletesAKeptOne() =
    runTest {
      present["tape.jpg"] = "old"
      files.keep(tape)

      files.sweep(setOf(tape))

      assertTrue(present.isEmpty())
    }

  @Test
  fun replace_cancelledMidWrite_keepsTheOldOneDeletesTheAsideFileAndStaysCancelled() =
    runTest {
      present["tape.jpg"] = "old"
      val writing = CompletableDeferred<Unit>()
      val job =
        launch {
          files.replace(tape) {
            present[it] = "half"
            writing.complete(Unit)
            awaitCancellation()
          }
        }
      writing.await()

      job.cancelAndJoin()

      assertTrue(job.isCancelled)
      assertEquals(mapOf("tape.jpg" to "old"), present)
    }

  @Test
  fun replace_asideFileCannotBeDeleted_saysThePictureWasNotPlacedAndDoesNotThrow() =
    runTest {
      present["tape.jpg"] = "old"
      deleteFails = true

      val placed =
        files.replace(tape) {
          present[it] = "half"
          false
        }

      assertFalse(placed)
      assertEquals("old", present["tape.jpg"])
    }

  @Test
  fun sweep_filesOfTapesOffTheShelf_areDeletedAndThePicturesOfTheOthersKept() =
    runTest {
      present["tape.jpg"] = "kept"
      present["gone.jpg"] = "stale"
      present["gone.aside.jpg"] = "stale"
      present["other.jpg"] = "stale"

      files.sweep(setOf(tape))

      assertEquals(setOf("tape.jpg"), present.keys)
    }

  @Test
  fun sweep_fileLeftAsideByAStopMidWrite_isDeletedThoughItsTapeIsOnTheShelf() =
    runTest {
      present["tape.jpg"] = "kept"
      present["tape.aside.jpg"] = "left"

      files.sweep(setOf(tape))

      assertEquals(setOf("tape.jpg"), present.keys)
    }

  @Test
  fun sweep_aFileCannotBeDeleted_doesNotThrowAndLeavesIt() =
    runTest {
      present["tape.jpg"] = "kept"
      present["gone.jpg"] = "stale"
      deleteFails = true

      files.sweep(setOf(tape))

      assertEquals(setOf("tape.jpg", "gone.jpg"), present.keys)
    }

  @Test
  fun sweep_theDirectoryCannotBeListed_doesNotThrow() =
    runTest {
      present["gone.jpg"] = "stale"
      listFails = true

      files.sweep(setOf(tape))

      assertEquals(setOf("gone.jpg"), present.keys)
    }
}
