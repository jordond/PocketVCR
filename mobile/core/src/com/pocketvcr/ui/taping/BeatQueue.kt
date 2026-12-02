package com.pocketvcr.ui.taping

import androidx.compose.runtime.Immutable

// What a beat lasts on a tape of up to [UnhurriedVideos] videos, and the most it lasts on a longer one.
internal const val BeatMillis = 450L

// Past this many videos, the beats that wait share [BacklogMillis] between them.
internal const val UnhurriedVideos = 4
internal const val BacklogMillis = 1800L

/**
 * Holds one video's turn to be wound on: the video's place in the add, counted from 0, and when its turn runs on the
 * motion clock.
 */
@Immutable
internal data class Beat(
  val index: Int,
  val startMillis: Long,
  val lengthMillis: Long,
) {
  val endMillis: Long
    get() = startMillis + lengthMillis
}

/**
 * Says where the beats are at one moment: how many are [done], which is [playing] if any, and how far through it.
 */
@Immutable
internal data class BeatMoment(
  val done: Int,
  val playing: Int?,
  val progress: Float,
)

/**
 * Queues one beat for each video of an add of [videos] as it becomes ready, in the videos' order. The beats play one
 * after another and never before the moment they were asked for.
 */
@Immutable
internal data class BeatQueue(
  val videos: Int,
  val beats: List<Beat> = emptyList(),
) {
  val endMillis: Long?
    get() = beats.lastOrNull()?.endMillis

  /**
   * Queues beats until [count] videos have one. The beats that have not begun are timed again with the new ones, so
   * a backlog on a long tape still clears in [BacklogMillis].
   */
  fun ready(
    count: Int,
    nowMillis: Long,
  ): BeatQueue {
    val upTo = count.coerceAtMost(videos)
    if (upTo <= beats.size) return this
    val begun = beats.filter { it.startMillis <= nowMillis }
    val from = maxOf(nowMillis, begun.lastOrNull()?.endMillis ?: nowMillis)
    val length = beatLength(videos, waiting = upTo - begun.size)
    val waiting = List(upTo - begun.size) { place -> Beat(begun.size + place, from + place * length, length) }
    return copy(beats = begun + waiting)
  }

  /**
   * Forgets the beats that have not begun, as when the run is left to go on in the background.
   */
  fun dropWaiting(nowMillis: Long): BeatQueue = copy(beats = beats.filter { it.startMillis <= nowMillis })

  fun at(nowMillis: Long): BeatMoment {
    val playing = beats.firstOrNull { it.startMillis <= nowMillis && nowMillis < it.endMillis }
    val progress =
      if (playing == null || playing.lengthMillis <= 0L) {
        0f
      } else {
        (nowMillis - playing.startMillis).toFloat() / playing.lengthMillis
      }
    return BeatMoment(done = beats.count { it.endMillis <= nowMillis }, playing = playing?.index, progress = progress)
  }
}

/**
 * Gives a beat its whole length on a short tape, and on a long one only its share of [BacklogMillis] when more
 * [waiting] beats than fit are queued.
 */
internal fun beatLength(
  videos: Int,
  waiting: Int,
): Long = if (videos <= UnhurriedVideos) BeatMillis else minOf(BeatMillis, BacklogMillis / waiting.coerceAtLeast(1))
