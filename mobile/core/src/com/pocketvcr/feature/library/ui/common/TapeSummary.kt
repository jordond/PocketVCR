package com.pocketvcr.feature.library.ui.common

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.playable
import com.pocketvcr.core.model.tape.runtime
import com.pocketvcr.ui.sleeve.SleeveBlock
import com.pocketvcr.ui.sleeve.sleeveBlocks
import kotlin.time.Duration

@Immutable
internal data class TapeSummary(
  val videos: Int,
  val ready: Int,
  val missing: Int,
  // Not seen in the list yet.
  val notAdded: Int,
  val uncopied: Int = 0,
  val blocks: List<SleeveBlock>?,
  // Videos that are gone and play from the tape's own copy. The sleeve does not say it, only the tape details.
  val copyOnly: Int = 0,
  // Some of [copyOnly] may be left out of a limited selection rather than deleted.
  val copyOnlyOutside: Boolean = false,
  // The videos that play, each from its in point to its out point.
  val running: Duration,
) {
  val several: Boolean
    get() = videos > 1

  /**
   * Picks, in the order it matters: videos gone, videos still being made ready, videos whose copy
   * failed, how many there are. A tape whose only unready videos failed is not counted as one being
   * made. A tape of one says only that its video is being made ready.
   */
  val line: SleeveLine?
    get() =
      when {
        !several -> if (ready + missing + uncopied < videos) SleeveLine.BeingMade else null
        missing > 0 -> SleeveLine.Missing(missing, videos)
        ready + uncopied < videos -> SleeveLine.Ready(ready, videos)
        uncopied > 0 -> SleeveLine.Uncopied(uncopied, videos)
        else -> SleeveLine.Videos(videos)
      }
}

@Immutable
internal sealed interface SleeveLine {
  data object BeingMade : SleeveLine

  data class Videos(
    val count: Int,
  ) : SleeveLine

  data class Ready(
    val ready: Int,
    val of: Int,
  ) : SleeveLine

  data class Missing(
    val missing: Int,
    val of: Int,
  ) : SleeveLine

  data class Uncopied(
    val uncopied: Int,
    val of: Int,
  ) : SleeveLine
}

internal fun Tape.summary(
  gone: Set<PartId> = emptySet(),
  notAdded: Int = 0,
  unmade: Set<PartId> = emptySet(),
  failed: Set<PartId> = emptySet(),
  copyOnly: Set<PartId> = emptySet(),
  outside: Set<PartId> = emptySet(),
): TapeSummary =
  TapeSummary(
    videos = parts.size,
    ready = readyParts(gone, unmade),
    missing = parts.count { it.id in gone },
    notAdded = notAdded,
    uncopied = parts.count { it.id in failed && it.id !in gone },
    blocks = sleeveBlocks(sleeve, parts, gone, unmade),
    copyOnly = parts.count { it.id in copyOnly && it.id !in gone },
    copyOnlyOutside = parts.any { it.id in copyOnly && it.id in outside && it.id !in gone },
    running = if (parts.size > 1) playable(gone).runtime() else parts.runtime(),
  )

/**
 * Counts what the sleeve and the list call ready. A video whose copy is not there to play ([unmade])
 * is not, though it is still marked ready.
 */
internal fun Tape.readyParts(
  gone: Set<PartId>,
  unmade: Set<PartId> = emptySet(),
): Int = parts.count { it.ready && it.id !in gone && it.id !in unmade }
