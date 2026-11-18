package com.pocketvcr.feature.library.ui

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.playable
import com.pocketvcr.core.domain.tape.runtime
import com.pocketvcr.ui.components.SleeveBlock
import com.pocketvcr.ui.components.sleeveBlocks
import kotlin.time.Duration

/**
 * What a tape's sleeve says about its videos. A tape of one has [blocks] null and says
 * nothing more than it always did.
 */
@Immutable
internal data class TapeSummary(
  val videos: Int,
  val ready: Int,
  val missing: Int,
  /** Videos that could not be added and have not been seen in the list yet. */
  val notAdded: Int,
  /** Videos on the tape whose copy failed, which are not ready and are not being made either. */
  val uncopied: Int = 0,
  val blocks: List<SleeveBlock>?,
  /** The tape's running time: the videos that play, each from its in point to its out point. */
  val running: Duration,
) {
  val several: Boolean
    get() = videos > 1

  /**
   * What the second line says, in the order it matters: videos gone, videos still being made ready,
   * videos whose copy failed, how many there are. A tape whose only unready videos failed is not
   * counted as one being made. A tape of one says only that its video is being made ready, as it is
   * just after it was picked.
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
  /** The video of a tape of one is being made ready. */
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
): TapeSummary =
  TapeSummary(
    videos = parts.size,
    ready = readyParts(gone, unmade),
    missing = parts.count { it.id in gone },
    notAdded = notAdded,
    uncopied = parts.count { it.id in failed && it.id !in gone },
    blocks = sleeveBlocks(parts, gone, unmade),
    running = if (parts.size > 1) playable(gone).runtime() else parts.runtime(),
  )

/**
 * How many videos of the tape are ready and can be reached, which is what its sleeve and its list
 * count as ready. One whose copy is not there to play ([unmade]) is not, though it is still
 * marked ready.
 */
internal fun Tape.readyParts(
  gone: Set<PartId>,
  unmade: Set<PartId> = emptySet(),
): Int = parts.count { it.ready && it.id !in gone && it.id !in unmade }
