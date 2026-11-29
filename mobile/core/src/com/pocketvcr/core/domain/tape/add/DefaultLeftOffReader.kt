package com.pocketvcr.core.domain.tape.add

import androidx.compose.ui.graphics.ImageBitmap
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.model.tape.add.LeftOffFacts
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.media.ThumbnailOutcome
import com.pocketvcr.core.platform.media.VideoProber
import com.pocketvcr.core.platform.media.VideoThumbnail
import com.pocketvcr.core.platform.media.VideoThumbnailer
import com.pocketvcr.core.platform.media.infoOrNull
import com.pocketvcr.core.platform.media.metadata.RecordedDateReader
import com.pocketvcr.core.platform.media.metadata.recordedAtOrNull
import com.pocketvcr.core.platform.video.VideoDownloads
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.ZERO

/**
 * Reads a left-off video when its row asks, and keeps the last [MostPictures] frames, more than a dialog shows at once,
 * closing the one unused longest. One reader per dialog holder, so what it keeps goes with that holder.
 */
@ContributesBinding(AppScope::class)
@Inject
internal class DefaultLeftOffReader(
  private val prober: VideoProber,
  private val dates: RecordedDateReader,
  private val downloads: VideoDownloads,
  private val thumbnailer: VideoThumbnailer,
) : LeftOffReader {
  private val factsLock = Mutex()
  private val known = mutableMapOf<VideoRef, LeftOffFacts>()
  private val picturesLock = Mutex()
  private val pictures = LinkedHashMap<Pair<VideoRef, Int>, VideoThumbnail?>()

  override suspend fun facts(video: VideoRef): LeftOffFacts =
    factsLock.withLock {
      known.getOrPut(video) { LeftOffFacts(lengthOf(video), dates.recordedAtOrNull(video)) }
    }

  override suspend fun picture(
    video: VideoRef,
    heightPx: Int,
  ): ImageBitmap? =
    picturesLock.withLock {
      val key = video to heightPx
      if (key in pictures) {
        val kept = pictures.remove(key)
        pictures[key] = kept
        return@withLock kept?.image
      }
      val made = frameOf(video, heightPx)
      pictures[key] = made
      while (pictures.size > MostPictures) {
        val eldest = pictures.keys.first()
        pictures.remove(eldest)?.close()
      }
      made?.image
    }

  override fun release() {
    pictures.values.forEach { it?.close() }
    pictures.clear()
  }

  private suspend fun frameOf(
    video: VideoRef,
    heightPx: Int,
  ): VideoThumbnail? =
    try {
      (thumbnailer.thumbnail(video, ZERO, heightPx) as? ThumbnailOutcome.Made)?.thumbnail
    } catch (cancelled: CancellationException) {
      throw cancelled
    } catch (_: Exception) {
      null
    }

  private suspend fun lengthOf(video: VideoRef): Duration? =
    try {
      downloads.pending(video)?.duration ?: prober.infoOrNull(video)?.duration
    } catch (cancelled: CancellationException) {
      throw cancelled
    } catch (_: Exception) {
      null
    }

  private companion object {
    const val MostPictures = 24
  }
}
