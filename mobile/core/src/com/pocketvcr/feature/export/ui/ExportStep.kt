package com.pocketvcr.feature.export.ui

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import com.pocketvcr.core.model.export.ExportQuality
import com.pocketvcr.core.model.export.OwnText
import com.pocketvcr.core.model.look.PictureShape
import com.pocketvcr.core.model.look.WideTube
import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.share.StoryLimit
import kotlin.time.Duration

@Immutable
internal sealed interface ExportStep {
  val holdsAFile: Boolean
    get() = false

  data class Options(
    val quality: ExportQuality,
    val shape: PictureShape,
    /**
     * The copy's width over its height, in [shape].
     */
    val aspect: Float,
    /**
     * The ratio of the shape that leaves the picture alone: the tape's frame.
     */
    val own: Float,
    val output: OutputSize,
    val length: Duration,
    val offered: List<ExportQuality>,
    val locked: Set<ExportQuality>,
    /**
     * A guest's copy has the watermark and the store sells the card that takes it off, so the
     * options say so. Where the store is closed the row is left out, and the copy still has it.
     */
    val askAboutWatermark: Boolean,
    val text: TextChoice,
    val texts: List<TextChoice> = TextChoice.entries,
    val lockedTexts: Set<TextChoice> = emptySet(),
    val ownText: OwnText = OwnText(),
    /**
     * Counts the title's characters that fit the narrowest picture it is drawn on.
     */
    val ownCapacity: Int = 0,
    /**
     * The video's thumbnail when the copy's picture cannot be rendered. Null until one arrives.
     */
    val preview: ImageBitmap?,
    /**
     * Whether the preview plays the copy in place of [preview].
     */
    val previewPlaying: Boolean = false,
    /**
     * Whether the playing copy has shown a picture. Until it has, [preview] stays over it.
     */
    val previewShown: Boolean = false,
    val estimateBytes: Long?,
    /**
     * Null when the estimate or the free space is not known.
     */
    val enoughSpace: Boolean?,
    val anotherTapeExporting: Boolean,
    /**
     * Null for a tape of one, which looks as it always did.
     */
    val contents: ExportContents? = null,
    val allGone: Boolean = false,
    /**
     * Whether the copy starts with the tape leader.
     */
    val leader: Boolean = false,
    /**
     * Whether the copy has the tape hiss.
     */
    val hiss: Boolean = true,
  ) : ExportStep {
    val canStart: Boolean
      get() = !anotherTapeExporting && enoughSpace != false && !allGone
  }

  data class Progress(
    val fraction: Float,
    val remaining: Duration?,
    val confirmCancel: Boolean,
    val waiting: Boolean = false,
    val choices: ExportChoices,
    /**
     * The copy's picture as the options showed it, and its width over its height. Null when none was rendered.
     */
    val picture: ImageBitmap? = null,
    val aspect: Float = WideTube.aspect,
  ) : ExportStep

  data class Done(
    val output: VideoRef,
    val name: String,
    val choices: ExportChoices,
    /**
     * Null when the store shows nothing here, which is always where it is closed.
     */
    val offer: CopyOffer? = null,
    /**
     * The copy's picture as the options showed it, and its width over its height. Null when none was rendered.
     */
    val picture: ImageBitmap? = null,
    val aspect: Float = WideTube.aspect,
    val length: Duration = Duration.ZERO,
    /**
     * Set once this copy is in the gallery.
     */
    val saved: Boolean = false,
    /**
     * Why a story would not take this copy. Null when it would.
     */
    val storyLimit: StoryLimit? = null,
  ) : ExportStep {
    override val holdsAFile: Boolean = true
  }

  data class Failed(
    val error: MediaError,
  ) : ExportStep {
    override val holdsAFile: Boolean = true
  }
}
