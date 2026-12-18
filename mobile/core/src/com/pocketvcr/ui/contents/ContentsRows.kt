package com.pocketvcr.ui.contents

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.contents
import com.pocketvcr.core.model.tape.prepare.PrepareProgress
import com.pocketvcr.core.model.tape.prepare.PreparingPart
import com.pocketvcr.core.model.tape.prepare.fractionDone
import com.pocketvcr.core.model.tape.prepare.inFlight
import com.pocketvcr.designsystem.theme.SleeveColor
import com.pocketvcr.ui.sleeve.OrderMarkKind
import com.pocketvcr.ui.sleeve.partColors
import kotlin.time.Duration
import kotlin.time.Instant

internal enum class RowKind {
  Plays,

  Preparing,
  Gone,

  /**
   * Marks, in the player only, a video that could be reached and was not made to play this time, so the tape skips it.
   */
  Skipped,

  /**
   * Marks, in the player only, a video made ready after the tape went in, so it plays the next time.
   */
  Later,

  /**
   * Marks a video that could not be made ready and was left off the tape. Its row is seen once.
   */
  Failed,

  /**
   * Holds a video on the tape whose copy could not be made: one the tape had before the app was stopped, or the one left
   * when the others were taken off. It does not play until tried again, and it is never taken off for the user.
   */
  Uncopied,

  /**
   * Holds a video on the tape whose copy was stopped and is held (`PrepareProgress.Stopped`). It is taken up when the app
   * next comes to the front, or when it is tried again.
   */
  Stopped,
}

@Immutable
internal data class ContentsEntry(
  val id: PartId,
  val kind: RowKind,
  val recordedAt: Instant?,
  /**
   * Counts only the videos that play, from 1.
   */
  val number: Int?,
  /**
   * Holds the trimmed length. [sourceLength] is the whole video.
   */
  val length: Duration,
  val sourceLength: Duration,
  val trimmed: Boolean,
  /**
   * Says the stored trim no longer fits the video.
   */
  val unfit: Boolean,
  /**
   * Gives the counter reading where the video starts, or null when it does not play.
   */
  val start: Duration?,
  /**
   * Stays null while it waits its turn.
   */
  val progress: Float?,
  /**
   * Says the video may be outside a limited photo selection, so choosing photos could bring it back.
   */
  val outside: Boolean,
  /**
   * Follows [number], so a video that does not play has none. Video 1 has the tape's sleeve colour.
   */
  val color: SleeveColor? = null,
  /**
   * Says the video is gone and the tape plays its own copy of it.
   */
  val copyOnly: Boolean = false,
) {
  val plays: Boolean
    get() = kind == RowKind.Plays

  /**
   * Follows [plays]: Trim needs a copy to cut, and a video to cut it from.
   */
  val canTrim: Boolean
    get() = plays

  val canRetry: Boolean
    get() = kind == RowKind.Uncopied || kind == RowKind.Stopped

  /**
   * Lets a video being made ready change place too: its copy does not depend on where it plays.
   */
  fun canMove(videos: Int): Boolean = (plays || kind == RowKind.Preparing) && videos > 1
}

/**
 * Lists the videos of [tape] in order, then the videos that failed and were left off it. [probed] fits each stored trim
 * to what was found on the device. [parked] holds the videos the player left out of a play and why, when it is not
 * that they are gone. [copyOnly] holds the gone videos that play from the tape's own copy.
 */
internal fun contentsRows(
  tape: Tape,
  gone: Set<PartId>,
  outside: Set<PartId>,
  probed: Map<PartId, Duration>,
  preparing: List<PreparingPart>,
  parked: Map<PartId, RowKind> = emptyMap(),
  copyOnly: Set<PartId> = emptySet(),
): List<ContentsEntry> {
  val mine = preparing.filter { it.tape == tape.id }
  val progressOf = mine.reversed().associateBy({ it.part }, { it.progress })
  val kinds =
    tape.parts.associate { part ->
      val progress = progressOf[part.id]
      part.id to
        when {
          part.id in gone -> parked[part.id] ?: RowKind.Gone
          progress is PrepareProgress.Failed -> RowKind.Uncopied
          progress == PrepareProgress.Stopped -> RowKind.Stopped
          progress?.inFlight == true -> RowKind.Preparing
          part.ready -> RowKind.Plays
          else -> RowKind.Preparing
        }
    }
  val left = kinds.filterValues { it != RowKind.Plays }.keys
  val colors = partColors(tape.sleeve, tape.parts.size)
  val onTape =
    tape.contents(left, probed).map { entry ->
      val part = entry.part
      val progress = progressOf[part.id]
      ContentsEntry(
        id = part.id,
        kind = kinds.getValue(part.id),
        recordedAt = part.recordedAt,
        number = entry.number,
        length = entry.length,
        sourceLength = part.sourceLength,
        trimmed = part.trimmed,
        unfit = entry.unfit,
        start = entry.start,
        progress = progress?.fractionDone,
        outside = part.id in outside,
        color = entry.number?.let { colors[it - 1] },
        copyOnly = part.id in copyOnly,
      )
    }
  val held = tape.parts.mapTo(mutableSetOf()) { it.id }
  val failed =
    mine
      .filter { it.progress is PrepareProgress.Failed && it.part !in held }
      .map { entry ->
        ContentsEntry(
          id = entry.part,
          kind = RowKind.Failed,
          recordedAt = null,
          number = null,
          length = Duration.ZERO,
          sourceLength = Duration.ZERO,
          trimmed = false,
          unfit = false,
          start = null,
          progress = null,
          outside = false,
        )
      }
  return onTape + failed
}

internal fun List<ContentsEntry>.moved(
  from: Int,
  to: Int,
): List<ContentsEntry> {
  if (from !in indices || to !in indices || from == to) return this
  val order = toMutableList().apply { add(to, removeAt(from)) }
  val colors = filter { it.plays }.map { it.color }
  var number = 0
  var at = Duration.ZERO
  return order.map { row ->
    if (row.plays) {
      number += 1
      row.copy(number = number, start = at, color = colors[number - 1]).also { at += row.length }
    } else {
      row
    }
  }
}

/**
 * Drops the videos taken off since this order was made, and puts those added since, from [current], last.
 */
internal fun List<PartId>.reconciled(current: List<PartId>): List<PartId> {
  val now = current.toSet()
  val known = toSet()
  return filter { it in now } + current.filter { it !in known }
}

internal fun ContentsEntry.markKind(): OrderMarkKind =
  when (kind) {
    RowKind.Gone, RowKind.Failed, RowKind.Uncopied, RowKind.Skipped -> OrderMarkKind.Gone
    RowKind.Later -> OrderMarkKind.Empty
    RowKind.Preparing, RowKind.Stopped -> OrderMarkKind.Empty
    RowKind.Plays -> number?.let { OrderMarkKind.Numbered(it) } ?: OrderMarkKind.Empty
  }

internal enum class SheetLine {
  Skips,
  Unplayed,
  Later,
  Uncopied,
  Stopped,
  NotReady,
  Playing,
  Length,
}

internal fun ContentsEntry.sheetLine(playing: Boolean): SheetLine =
  when (kind) {
    RowKind.Gone -> SheetLine.Skips
    RowKind.Skipped -> SheetLine.Unplayed
    RowKind.Later -> SheetLine.Later
    RowKind.Failed, RowKind.Uncopied -> SheetLine.Uncopied
    RowKind.Stopped -> SheetLine.Stopped
    RowKind.Preparing -> SheetLine.NotReady
    RowKind.Plays -> if (playing) SheetLine.Playing else SheetLine.Length
  }

internal enum class RowTag(
  val danger: Boolean,
) {
  Failed(danger = true),
  Uncopied(danger = true),
  Stopped(danger = false),
  Missing(danger = true),
  Unfit(danger = false),
  Trimmed(danger = false),
}

internal val ContentsEntry.tagKind: RowTag?
  get() =
    when {
      kind == RowKind.Failed -> RowTag.Failed
      kind == RowKind.Uncopied -> RowTag.Uncopied
      kind == RowKind.Stopped -> RowTag.Stopped
      kind == RowKind.Gone -> RowTag.Missing
      kind == RowKind.Preparing -> null
      unfit -> RowTag.Unfit
      trimmed -> RowTag.Trimmed
      else -> null
    }

internal enum class RowNote(
  val danger: Boolean,
) {
  Failed(danger = true),
  Uncopied(danger = true),
  Stopped(danger = false),
  Outside(danger = false),
  Gone(danger = false),
  CopyOnly(danger = false),
  CopyOnlyOutside(danger = false),
  Making(danger = false),
  Waiting(danger = false),
  Unfit(danger = false),
  Only(danger = false),
}

/**
 * Lists the row's notes in order. A video that plays from the tape's own copy says so, and that it may be outside the
 * selection when [ContentsEntry.outside]. On a tape of one ([only]) a row
 * also says why it cannot be taken off, since "Take off" is dead there.
 */
internal fun ContentsEntry.noteKinds(only: Boolean): List<RowNote> {
  val own =
    when {
      kind == RowKind.Failed -> RowNote.Failed
      kind == RowKind.Uncopied -> RowNote.Uncopied
      kind == RowKind.Stopped -> RowNote.Stopped
      kind == RowKind.Gone -> if (outside) RowNote.Outside else RowNote.Gone
      kind == RowKind.Preparing -> if (progress != null) RowNote.Making else RowNote.Waiting
      unfit -> RowNote.Unfit
      else -> null
    }
  return listOfNotNull(
    own,
    (if (outside) RowNote.CopyOnlyOutside else RowNote.CopyOnly).takeIf { copyOnly && plays },
    RowNote.Only.takeIf { only && kind != RowKind.Failed },
  )
}
