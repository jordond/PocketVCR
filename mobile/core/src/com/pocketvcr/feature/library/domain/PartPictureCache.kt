package com.pocketvcr.feature.library.domain

import androidx.compose.ui.graphics.ImageBitmap
import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.platform.media.PartPictures
import com.pocketvcr.core.platform.media.labelMoment
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Duration

/**
 * The pictures of the videos of the tape a screen shows, drawn in [scope]. Each is made again when
 * it is a different one: when the moment it is taken at moves, which a trim of either end does, and
 * when its copy is ready, which a picture made before it may have lacked. A picture that cannot be
 * made leaves the video blank, except that the old one is not kept for another frame.
 */
internal class PartPictureCache(
  private val source: PartPictures,
  private val scope: CoroutineScope,
) {
  private val mutable = MutableStateFlow<Map<PartId, ImageBitmap>>(emptyMap())
  val pictures: StateFlow<Map<PartId, ImageBitmap>> = mutable

  private val drawn = mutableMapOf<PartId, PictureKey>()
  private val drawing = mutableMapOf<PartId, Job>()

  /** Draws what [tape] needs, and lets go of the videos that are not on it any more. */
  fun show(tape: Tape) {
    val here = tape.parts.mapTo(mutableSetOf()) { it.id }
    (drawn.keys - here).forEach { gone ->
      drawn.remove(gone)
      drawing.remove(gone)?.cancel()
    }
    mutable.update { pictures -> pictures.filterKeys { it in here } }
    tape.parts.forEach { part ->
      val key = PictureKey(part.labelMoment, part.ready)
      val before = drawn.put(part.id, key)
      if (before == key) return@forEach
      val framed = before?.moment == key.moment
      drawing.remove(part.id)?.cancel()
      drawing[part.id] =
        scope.launch {
          val picture = source.picture(part)
          mutable.update { pictures ->
            when {
              picture != null -> pictures + (part.id to picture)
              framed -> pictures
              else -> pictures - part.id
            }
          }
        }
    }
  }

  private data class PictureKey(
    val moment: Duration,
    val ready: Boolean,
  )
}
