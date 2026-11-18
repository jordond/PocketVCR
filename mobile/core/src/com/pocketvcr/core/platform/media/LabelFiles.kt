package com.pocketvcr.core.platform.media

import co.touchlab.kermit.Logger
import com.pocketvcr.core.domain.tape.TapeId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

private const val LabelExtension = ".jpg"
private const val AsideSuffix = ".aside"

private val Log = Logger.withTag("LabelFiles")

/**
 * How a tape's label picture file is replaced and swept, with the file operations passed in so
 * that the order of the steps can be tested without a disk. A picture is written aside and moved
 * into place once whole, so that one that fails leaves the old one.
 */
internal class LabelFiles(
  private val exists: (String) -> Boolean,
  private val delete: suspend (String) -> Unit,
  private val move: suspend (from: String, to: String) -> Unit,
  private val list: () -> List<String>,
) {
  fun nameOf(tape: TapeId): String = tape.value + LabelExtension

  /** Ends in the picture's own extension, which the encoder reads the format from. */
  fun asideOf(tape: TapeId): String = tape.value + AsideSuffix + LabelExtension

  /** False when [write] could not make the picture or the move failed. Either way the old picture is left and the aside file is not. */
  suspend fun replace(
    tape: TapeId,
    write: suspend (aside: String) -> Boolean,
  ): Boolean {
    val aside = asideOf(tape)
    var placed = false
    try {
      if (write(aside)) {
        move(aside, nameOf(tape))
        placed = true
      }
    } catch (cancelled: CancellationException) {
      throw cancelled
    } catch (failure: Exception) {
      Log.e(failure) { "Could not put the label picture of ${tape.value} in place" }
    } finally {
      if (!placed) withContext(NonCancellable) { discard(aside) }
    }
    return placed
  }

  private suspend fun discard(name: String) {
    try {
      if (exists(name)) delete(name)
    } catch (cancelled: CancellationException) {
      throw cancelled
    } catch (failure: Exception) {
      Log.w(failure) { "Could not delete $name" }
    }
  }

  /**
   * Deletes every file that is not the picture of one of [tapes]. That takes a file left aside
   * when the app was stopped mid-write, so the caller holds off every [replace] while it runs. A
   * sweep clears what nothing needs, so a file it cannot list or delete is written to the log and
   * left for the next one rather than thrown at whoever started this one.
   */
  suspend fun sweep(tapes: Set<TapeId>) {
    val kept = tapes.mapTo(mutableSetOf(), ::nameOf)
    val names =
      try {
        list()
      } catch (failure: Exception) {
        Log.w(failure) { "Could not list the label pictures" }
        return
      }
    for (name in names) if (name !in kept) discard(name)
  }
}
