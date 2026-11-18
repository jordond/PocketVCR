package com.pocketvcr.feature.library.ui.contents

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.core.domain.tape.PrepareProgress
import com.pocketvcr.core.domain.tape.PreparingPart
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.contents
import com.pocketvcr.core.domain.tape.fractionDone
import com.pocketvcr.core.domain.tape.inFlight
import com.pocketvcr.ui.components.OrderMarkKind
import kotlin.time.Duration
import kotlin.time.Instant

/** What a video of a tape is doing, which is what its row says and which actions it has. */
internal enum class RowKind {
  /** It is ready and its video can be reached, so it plays and has a number. */
  Plays,

  /** It is being made ready, or waits for its turn, and has no number yet. */
  Preparing,

  /** Its video cannot be reached any more. */
  Gone,

  /** In the player: it could be reached and not made to play this time, so the tape skips it. */
  Skipped,

  /** In the player: it was made ready after the tape went in, so it plays the next time. */
  Later,

  /** It could not be made ready and was left off the tape. Its row is there to be seen once. */
  Failed,

  /**
   * It is on the tape, and its copy could not be made: a video the tape had before the app was
   * stopped, or the one left when the others were taken off. It does not play until it is tried
   * again, and it is never taken off for the user.
   */
  Uncopied,

  /**
   * It is on the tape, and the making of its copy was stopped and is held (`PrepareProgress.Stopped`).
   * It is taken up when the app next comes to the front, or now when it is tried again.
   */
  Stopped,
}

/** One row of the list: a video of the tape, or a video that could not be added. */
@Immutable
internal data class ContentsEntry(
  val id: PartId,
  val kind: RowKind,
  val recordedAt: Instant?,
  /** Among the videos that play, from 1. */
  val number: Int?,
  /** What of the video is on the tape. */
  val length: Duration,
  /** The whole video. */
  val sourceLength: Duration,
  val trimmed: Boolean,
  /** The stored trim no longer fits the video. */
  val unfit: Boolean,
  /** The counter reading where it starts, when it plays. */
  val start: Duration?,
  /** How far its copy has got, null while it waits its turn. */
  val progress: Float?,
  /** Its video may be outside a limited photo selection, so choosing photos could bring it back. */
  val outside: Boolean,
) {
  val plays: Boolean
    get() = kind == RowKind.Plays

  /** Trim needs a copy to cut, and a video to cut it from. */
  val canTrim: Boolean
    get() = plays

  /** Its copy failed or was stopped while it is on the tape, so "Try again" makes it. */
  val canRetry: Boolean
    get() = kind == RowKind.Uncopied || kind == RowKind.Stopped

  /** A video that plays has a handle, but not on a tape of one, where there is nothing to pass. */
  fun canDrag(videos: Int): Boolean = plays && videos > 1
}

/**
 * The rows of [tape]: its videos in order, then the videos that failed and were left off it.
 * [probed] fits each stored trim to what was found on the device, and [preparing] says how far each
 * video's copy has got.
 */
internal fun contentsRows(
  tape: Tape,
  gone: Set<PartId>,
  outside: Set<PartId>,
  probed: Map<PartId, Duration>,
  preparing: List<PreparingPart>,
  /** The videos that are left out of a play, and why, when it is not that they are gone: the player knows. */
  parked: Map<PartId, RowKind> = emptyMap(),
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
  // Only a video that plays has a number and a place on the tape, so the others are left out of the count.
  val left = kinds.filterValues { it != RowKind.Plays }.keys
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

/**
 * The rows as they stand while one is held and dragged: [from] moved to [to], with the numbers and
 * the counter readings worked out again as the rows pass each other.
 */
internal fun List<ContentsEntry>.moved(
  from: Int,
  to: Int,
): List<ContentsEntry> {
  if (from !in indices || to !in indices || from == to) return this
  val order = toMutableList().apply { add(to, removeAt(from)) }
  var number = 0
  var at = Duration.ZERO
  return order.map { row ->
    if (row.plays) {
      number += 1
      row.copy(number = number, start = at).also { at += row.length }
    } else {
      row
    }
  }
}

/**
 * This order, put against the videos [current] that are on the tape now: those taken off since are
 * left out, and those added since come last, as they were put on the tape.
 */
internal fun List<PartId>.reconciled(current: List<PartId>): List<PartId> {
  val now = current.toSet()
  val known = toSet()
  return filter { it in now } + current.filter { it !in known }
}

/** What the number of a video is drawn as. A video that failed, on the tape or off it, has none either, and is marked like one that is gone. */
internal fun ContentsEntry.markKind(): OrderMarkKind =
  when (kind) {
    RowKind.Gone, RowKind.Failed, RowKind.Uncopied, RowKind.Skipped -> OrderMarkKind.Gone
    RowKind.Later -> OrderMarkKind.Empty
    RowKind.Preparing, RowKind.Stopped -> OrderMarkKind.Empty
    RowKind.Plays -> number?.let { OrderMarkKind.Numbered(it) } ?: OrderMarkKind.Empty
  }

/** What the player's list says under a video's date. */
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

/** A video whose copy failed or was stopped says that, and not that it is still being made ready. */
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

/** The tag on a row's figures, when it has one. */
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

/** The lines a row says about itself under its figures. */
internal enum class RowNote(
  val danger: Boolean,
) {
  Failed(danger = true),
  Uncopied(danger = true),
  Stopped(danger = false),
  Outside(danger = false),
  Gone(danger = false),
  Making(danger = false),
  Waiting(danger = false),
  Unfit(danger = false),
  Only(danger = false),
}

/**
 * What a row says about itself, in order. A video on a tape of one ([only]) says why it cannot be
 * taken off as well, whatever else it says, since "Take off" is dead there.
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
  return listOfNotNull(own, RowNote.Only.takeIf { only && kind != RowKind.Failed })
}
