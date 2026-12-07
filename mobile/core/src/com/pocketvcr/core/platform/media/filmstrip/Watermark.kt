package com.pocketvcr.core.platform.media.filmstrip

import co.touchlab.kermit.Logger
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.ktx.nullOnFailure
import com.pocketvcr.core.model.export.OnScreenText
import com.pocketvcr.core.model.look.PictureRatio
import com.pocketvcr.core.model.look.VhsLook
import com.pocketvcr.core.model.tape.PictureTurn
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.media.VideoProber
import com.pocketvcr.core.platform.media.infoOrNull
import com.pocketvcr.resources.Res
import dev.jordond.filmstrip.effects.overlay.ImageOverlay
import dev.jordond.filmstrip.geometry.Corner
import dev.jordond.filmstrip.media.ImageSource
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.jetbrains.compose.resources.ExperimentalResourceApi

private val Log = Logger.withTag("Watermark")

private const val WatermarkFile = "files/watermark/watermark.png"

// `brand/watermark.svg` is 740 units wide for a type size of 100.
private const val WidthOverTypeSize = 7.4f

private const val TypeSizeOfShortSide = 0.064f

internal const val InsetOfShortSide = 0.04f

private const val UnknownAspect = 16f / 9f

/**
 * Read once. Null when it cannot be read, and then a copy that needs it is not made.
 */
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
      read ?: nullOnFailure(Log, "The watermark could not be read") { Res.readBytes(WatermarkFile).also { read = it } }
    }
}

/**
 * Hands the guest watermark to the engine as bytes, since a bundled file has no path on a phone and
 * filmstrip takes no path in the browser, and as a picture, since the engine sets text in system fonts
 * and the name is in ours.
 */
@Inject
internal class WatermarkOverlays(
  private val picture: WatermarkPicture,
  private val prober: VideoProber,
) {
  /**
   * Sized for [video] alone, as it is seen once [turn] has turned it, and put clear of [text].
   */
  suspend fun overlay(
    video: VideoRef,
    look: VhsLook,
    turn: PictureTurn = PictureTurn.None,
    text: OnScreenText = OnScreenText.Off,
  ): ImageOverlay? = overlayFor(look.shape.crop?.aspect ?: videoAspect(video, turn) ?: UnknownAspect, text)

  /**
   * Sized for the shape every video in [frame] is given, and put clear of [text].
   */
  suspend fun overlay(
    frame: PictureRatio,
    look: VhsLook,
    text: OnScreenText = OnScreenText.Off,
  ): ImageOverlay? = overlayFor(look.shape.crop?.aspect ?: frame.aspect, text)

  private suspend fun overlayFor(
    aspect: Float,
    text: OnScreenText,
  ): ImageOverlay? {
    val bytes = picture.bytes() ?: return null
    return ImageOverlay(
      image = ImageSource.ofBytes(bytes),
      // A date stamp is along the bottom, and every other text along the top.
      corner = if (text is OnScreenText.DateStamp) Corner.TopEnd else Corner.BottomStart,
      margin = InsetOfShortSide,
      scale = watermarkScale(aspect),
    )
  }

  private suspend fun videoAspect(
    video: VideoRef,
    turn: PictureTurn,
  ): Float? =
    prober
      .infoOrNull(video)
      ?.displaySize
      ?.let(turn::of)
      ?.takeIf { it.width > 0 && it.height > 0 }
      ?.let { it.width.toFloat() / it.height }
}

/**
 * filmstrip sizes an overlay by the picture's width, and the type is sized from the short side.
 */
internal fun watermarkScale(aspect: Float): Float = TypeSizeOfShortSide * WidthOverTypeSize / maxOf(1f, aspect)
