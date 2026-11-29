package com.pocketvcr.core.platform.media.pictures

import co.touchlab.kermit.Logger
import co.touchlab.kermit.Severity
import com.pocketvcr.core.ktx.nullOnFailure
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.platform.storage.FileExtensions
import com.pocketvcr.core.platform.storage.writeAside

private const val LabelExtension = ".${FileExtensions.Jpeg}"
private const val AsideSuffix = ".aside"

private val Log = Logger.withTag("LabelFiles")

/**
 * Replaces and sweeps label picture files, with the file operations passed in so the order of steps
 * can be tested without a disk. A picture is written aside and moved in whole, so one that fails leaves
 * the old one.
 */
internal class LabelFiles(
  private val exists: (String) -> Boolean,
  private val delete: suspend (String) -> Unit,
  private val move: suspend (from: String, to: String) -> Unit,
  private val list: () -> List<String>,
) {
  fun nameOf(tape: TapeId): String = tape.value + LabelExtension

  /**
   * Ends in the picture's extension, which the encoder reads the format from.
   */
  fun asideOf(tape: TapeId): String = tape.value + AsideSuffix + LabelExtension

  /**
   * False when [write] or the move failed. Either way the old picture is left and the aside file is not.
   */
  suspend fun replace(
    tape: TapeId,
    write: suspend (aside: String) -> Boolean,
  ): Boolean {
    val aside = asideOf(tape)
    return writeAside(
      write = { placing(tape) { write(aside) } == true },
      place = { placing(tape) { move(aside, nameOf(tape)) } != null },
      discard = { discard(aside) },
    )
  }

  private suspend fun <T> placing(
    tape: TapeId,
    step: suspend () -> T,
  ): T? = nullOnFailure(Log, "Could not put the label picture of ${tape.value} in place", Severity.Error) { step() }

  private suspend fun discard(name: String) {
    nullOnFailure(Log, "Could not delete a label picture") { if (exists(name)) delete(name) }
  }

  /**
   * Deletes every file not the picture of one of [tapes], including a file left aside mid-write, so the
   * caller holds off every [replace] while it runs. A file it cannot list or delete is logged and left for
   * the next sweep, not thrown.
   */
  suspend fun sweep(tapes: Set<TapeId>) {
    val kept = tapes.mapTo(mutableSetOf(), ::nameOf)
    val names = nullOnFailure(Log, "Could not list the label pictures") { list() } ?: return
    for (name in names) if (name !in kept) discard(name)
  }
}
