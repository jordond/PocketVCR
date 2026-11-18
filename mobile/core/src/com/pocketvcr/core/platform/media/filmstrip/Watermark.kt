package com.pocketvcr.core.platform.media.filmstrip

import co.touchlab.kermit.Logger
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.look.PictureRatio
import com.pocketvcr.core.domain.look.VhsLook
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.platform.media.ProbeOutcome
import com.pocketvcr.core.platform.media.VideoProber
import com.pocketvcr.resources.Res
import dev.jordond.filmstrip.effects.overlay.ImageOverlay
import dev.jordond.filmstrip.geometry.Corner
import dev.jordond.filmstrip.media.ImageSource
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.jetbrains.compose.resources.ExperimentalResourceApi

private val Log = Logger.withTag("Watermark")

private const val WatermarkFile = "files/watermark/watermark.png"

/** The picture is 740 units wide for a type size of 100 (`brand/watermark.svg`). */
private const val WidthOverTypeSize = 7.4f

/** The type is this share of the picture's short side, and the inset this share. */
private const val TypeSizeOfShortSide = 0.064f

/** The watermark's inset from the picture's corner, as a share of its short side. */
internal const val InsetOfShortSide = 0.04f

/** The shape assumed for a video that will not say its own. */
private const val UnknownAspect = 16f / 9f

/** The watermark's PNG, read once. Null when it cannot be read, and then a copy that needs it is not made. */
internal fun interface WatermarkPicture {
  suspend fun bytes(): ByteArray?
}

@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
@Inject
internal class ResourceWatermarkPicture : WatermarkPicture {
  private val reading = Mutex()
  private var read: ByteArray? = null

  @OptIn(ExperimentalResourceApi::class)
  override suspend fun bytes(): ByteArray? =
    reading.withLock {
      read ?: try {
        Res.readBytes(WatermarkFile).also { read = it }
      } catch (cancelled: CancellationException) {
        throw cancelled
      } catch (cause: Exception) {
        Log.w(cause) { "The watermark could not be read" }
        null
      }
    }
}

/**
 * The watermark of a guest's copy. It is handed to the engine as bytes, because a bundled
 * file has no path on a phone and filmstrip takes no path in the browser, and as a picture and not
 * text, because the engine sets text in the system's fonts and the name is in ours.
 */
@Inject
internal class Watermarks(
  private val picture: WatermarkPicture,
  private val prober: VideoProber,
) {
  /** The overlay for a copy of [video] with [look], sized for the shape the copy will have. */
  suspend fun overlay(
    video: VideoRef,
    look: VhsLook,
  ): ImageOverlay? = overlayFor(look.shape.crop?.aspect ?: videoAspect(video) ?: UnknownAspect)

  /** The overlay for a copy of a tape in [frame] with [look]: sized for the shape every video in it is given. */
  suspend fun overlay(
    frame: PictureRatio,
    look: VhsLook,
  ): ImageOverlay? = overlayFor(look.shape.crop?.aspect ?: frame.aspect)

  private suspend fun overlayFor(aspect: Float): ImageOverlay? {
    val bytes = picture.bytes() ?: return null
    return ImageOverlay(
      image = ImageSource.ofBytes(bytes),
      corner = Corner.BottomStart,
      margin = InsetOfShortSide,
      scale = watermarkScale(aspect),
    )
  }

  private suspend fun videoAspect(video: VideoRef): Float? =
    (prober.probe(video) as? ProbeOutcome.Playable)
      ?.info
      ?.displaySize
      ?.takeIf { it.width > 0 && it.height > 0 }
      ?.let { it.width.toFloat() / it.height }
}

/**
 * The watermark's width as a share of the picture's width, which is how filmstrip sizes an
 * overlay. The type is sized from the short side, so a wide picture gets a narrower share.
 */
internal fun watermarkScale(aspect: Float): Float = TypeSizeOfShortSide * WidthOverTypeSize / maxOf(1f, aspect)
