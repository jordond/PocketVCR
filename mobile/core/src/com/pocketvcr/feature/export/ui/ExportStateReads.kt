package com.pocketvcr.feature.export.ui

import com.pocketvcr.core.model.config.PlacementShown
import com.pocketvcr.core.model.config.PromoId
import com.pocketvcr.core.model.config.item
import com.pocketvcr.core.model.config.shown
import com.pocketvcr.core.model.export.ExportQuality
import com.pocketvcr.core.model.export.ExportState
import com.pocketvcr.core.model.export.OwnTitle
import com.pocketvcr.core.model.export.step
import com.pocketvcr.core.model.look.PictureShape
import com.pocketvcr.core.model.look.VhsLook
import com.pocketvcr.core.model.look.WideTube
import com.pocketvcr.core.model.membership.allows
import com.pocketvcr.core.model.membership.allowsOwnText
import com.pocketvcr.core.model.membership.watermarked
import com.pocketvcr.core.model.tape.TapePart
import com.pocketvcr.core.model.tape.runtime
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.share.StoryLimit

internal val ExportModel.State.finishedOutput: VideoRef?
  get() = (export as? ExportState.Finished)?.output

internal val ExportModel.State.included: List<TapePart>
  get() = tape?.parts?.filter { it.id !in missing }.orEmpty()

/**
 * The tape's look with the shape and the hiss picked for this copy.
 */
internal val ExportModel.State.copyLook: VhsLook?
  get() = look?.let { it.copy(shape = shape ?: it.shape, tapeHiss = hiss ?: it.tapeHiss) }

private val ExportModel.State.contents: ExportContents?
  get() =
    tape?.parts?.takeIf { it.size > 1 }?.let { all ->
      ExportContents(included.size, all.size, (laid ?: included).runtime())
    }

private val ExportModel.State.copyOffer: CopyOffer?
  get() =
    offer?.let { shown ->
      CopyOffer(shown.target, shown.target.item?.let { prices?.get(it) }, standing.isMember)
    }

/**
 * The qualities shown: every offered one where the store is open, the card's among them locked.
 * Where it is closed, only those this standing allows, since the card cannot be had.
 */
internal val ExportModel.State.choosable: List<ExportQuality>
  get() = if (storeOpen) offered else offered.filter(standing::allows).ifEmpty { offered.take(1) }

internal val ExportModel.State.locked: Set<ExportQuality>
  get() = choosable.filterNotTo(mutableSetOf(), standing::allows)

/**
 * The on-screen text choices shown. Own text is locked for a guest where the store is open, and left out where
 * it is closed, since the card cannot be had.
 */
internal val ExportModel.State.texts: List<TextChoice>
  get() = TextChoice.entries.filter { it != TextChoice.Own || storeOpen || standing.allowsOwnText }

internal val ExportModel.State.lockedTexts: Set<TextChoice>
  get() = if (standing.allowsOwnText) emptySet() else texts.filterTo(mutableSetOf()) { it == TextChoice.Own }

/**
 * Counts the title's characters that fit the narrowest picture it is drawn on.
 */
internal val ExportModel.State.ownCapacity: Int
  get() = OwnTitle.capacity(OwnTitle.narrowest(laid ?: included, copyLook?.shape?.crop))

internal val ExportModel.State.askAboutWatermark: Boolean
  get() = storeOpen && standing.watermarked

internal val ExportModel.State.promoted: PromoId?
  get() = (offer as? PlacementShown.Promoted)?.promo?.takeIf { step is ExportStep.Done }

internal val ExportModel.State.step: ExportStep
  get() {
    val mine = tape?.id
    val picked = copyLook?.shape ?: PictureShape.Original
    val choices = ExportChoices(picked, quality, text, estimate)
    val picture = previews[text] ?: plainPreview
    // The shape that leaves the picture alone gives the tape's frame, which is its first video's.
    val own = tape?.frame?.aspect ?: WideTube.aspect
    val aspect = picked.crop?.aspect ?: own
    return when {
      export is ExportState.Running && export.tape == mine -> {
        ExportStep.Progress(
          fraction = export.fraction,
          remaining = export.remaining,
          confirmCancel = confirmCancel,
          waiting = export.waiting,
          choices = choices,
          picture = picture,
          aspect = aspect,
        )
      }
      export is ExportState.Finished && export.tape == mine -> {
        val length = copyLength(laid ?: included, madeWithLeader)
        ExportStep.Done(
          output = export.output,
          name = export.name,
          choices = choices.copy(quality = madeAt ?: quality, bytes = export.bytes ?: estimate),
          offer = copyOffer,
          picture = picture,
          aspect = aspect,
          length = length,
          saved = savedOutput == export.output,
          // The estimate is the most a copy could take, so only the size it came out at is held against it.
          storyLimit = StoryLimit.of(length, export.bytes, (madeAt ?: quality).heightPx),
        )
      }
      export is ExportState.Failed && export.tape == mine -> {
        ExportStep.Failed(export.error)
      }
      else -> {
        ExportStep.Options(
          quality = quality,
          shape = picked,
          aspect = aspect,
          own = own,
          output = outputSize(quality, aspect),
          length = copyLength(laid ?: included, leader),
          offered = choosable,
          locked = locked,
          texts = texts,
          lockedTexts = lockedTexts,
          ownText = ownText,
          ownCapacity = ownCapacity,
          askAboutWatermark = askAboutWatermark,
          text = text,
          preview = picture,
          previewPlaying = previewPlaying,
          previewShown = previewShown,
          estimateBytes = estimate,
          enoughSpace = if (estimate != null && freeBytes != null) estimate <= freeBytes else null,
          anotherTapeExporting = export is ExportState.Running,
          contents = contents,
          allGone = tape != null && tape.parts.all { it.id in missing },
          leader = leader,
          hiss = copyLook?.tapeHiss ?: true,
        )
      }
    }
  }
