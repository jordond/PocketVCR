package com.pocketvcr.core.data.tape

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.model.tape.video.VideoRef
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.update

/**
 * Holds the videos of tapes and parts that are off the shelf on an Undo offer, or whose put-back is
 * being written. [RoomTapeRepository] deletes the app's copy of a video and its access only once
 * neither the shelf nor any of these holds it, so a discard never deletes what an offer still needs.
 * One per app, since every holder makes removals of its own.
 *
 * A video is held once for each offer of it: [release] takes back one hold per video it is given.
 * Safe to call from any thread.
 *
 * Clearing the shelf removes every tape, those on offer included, so it first ends every offer
 * ([endAll]) by calling the ender each holder with an open offer gave [endOnClear].
 */
@SingleIn(AppScope::class)
@Inject
internal class VideosOnOffer {
  private val held = MutableStateFlow(emptyList<VideoRef>())
  private val enders = MutableStateFlow(emptySet<() -> Unit>())

  val videos: List<VideoRef>
    get() = held.value

  fun hold(videos: List<VideoRef>) = held.update { it + videos }

  fun release(videos: List<VideoRef>) = held.update { videos.fold(it) { rest, video -> rest - video } }

  /**
   * Calls [end] once when the shelf is cleared, unless it was given to [stopEndingOnClear] first. A
   * holder gives the same instance each time, kept in a field, since the set tells two enders apart
   * by equality.
   */
  fun endOnClear(end: () -> Unit) = enders.update { it + end }

  fun stopEndingOnClear(end: () -> Unit) = enders.update { it - end }

  /**
   * Ends every offer on the caller's thread, which must be the thread the holders make their offers on.
   */
  fun endAll() = enders.getAndUpdate { emptySet() }.forEach { it() }
}
