package com.pocketvcr.core.domain.export

import com.pocketvcr.core.data.membership.MembershipRepository
import com.pocketvcr.core.data.settings.SettingsRepository
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.tape.play.SettleFrame
import com.pocketvcr.core.domain.tape.play.TapeAvailability
import com.pocketvcr.core.model.export.ExportEstimate
import com.pocketvcr.core.model.export.ExportFrom
import com.pocketvcr.core.model.export.ExportQuality
import com.pocketvcr.core.model.export.ExportRequest
import com.pocketvcr.core.model.export.ExportTape
import com.pocketvcr.core.model.export.OnScreenText
import com.pocketvcr.core.model.export.exportFileName
import com.pocketvcr.core.model.look.VhsLook
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.TapePart
import com.pocketvcr.core.model.tape.play.PartToPlay
import com.pocketvcr.core.platform.media.TapeExporter
import com.pocketvcr.core.platform.media.VideoProber
import com.pocketvcr.core.platform.media.copies.TapeCopies
import com.pocketvcr.core.platform.media.copies.heldOffDevice
import com.pocketvcr.core.platform.storage.FreeSpace
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

private val FourK = ExportQuality.P2160

// Allows a height this far under 2160, since an encoder rounds a height down to its own alignment.
private const val EncoderAlignmentPx = 16

@ContributesBinding(AppScope::class)
@Inject
internal class DefaultPlanExport(
  private val settleFrame: SettleFrame,
  private val availability: TapeAvailability,
  private val settings: SettingsRepository,
  private val inputs: ExportInputs,
  private val exporter: TapeExporter,
  private val freeSpace: FreeSpace,
  private val membership: MembershipRepository,
  private val copies: TapeCopies,
  private val prober: VideoProber,
) : PlanExport {
  override suspend fun settle(stored: Tape): ExportTape {
    val tape = settleFrame(stored)
    val loss = availability.lost(tape)
    // A held copy that does not play leaves its part with nothing to export, as in the player.
    val unplayable =
      tape.parts.filter { it.id in loss.copyOnly && copies.heldOffDevice(it, prober) == null }.map { it.id }
    return ExportTape(tape, loss.gone + unplayable)
  }

  override suspend fun qualities(
    tape: Tape,
    included: List<TapePart>,
    leader: Boolean,
  ): List<ExportQuality> {
    val look = tape.look ?: settings.settings.value.defaultLook()
    val from = availability.exportFrom(tape)
    if (included.isEmpty()) return ExportQuality.UpTo1080
    val laid = inputs.found(included, from)
    val height = exporter.frameHeight(laid, tape.frame, from, look) ?: return ExportQuality.UpTo1080
    val fits = ExportQuality.UpTo1080.filter { it.heightPx <= height }.ifEmpty { listOf(ExportQuality.entries.first()) }
    return if (height >= FourK.heightPx &&
      writes4K(laid, tape, from, look, leader)
    ) {
      fits + FourK
    } else {
      fits
    }
  }

  /**
   * Says whether a copy can be 4K: it is made from one whole video whose shorter side is 4K's, and this device's
   * encoder writes it that tall. A frame's height alone says neither: a tape of tall screen recordings has a frame
   * over 2160 tall laid from copies 1080 wide, and a portrait 1440p video is 2560 tall.
   *
   * The encoder is asked only once the video is known to be 4K, and never where the customer cannot have the card.
   */
  private suspend fun writes4K(
    laid: List<PartToPlay>,
    tape: Tape,
    from: ExportFrom,
    look: VhsLook,
    leader: Boolean,
  ): Boolean {
    if (!membership.storeOpen && !membership.standing.value.isMember) return false
    val shortSide = exporter.wholeVideoShortSide(laid, from) ?: return false
    if (shortSide < FourK.heightPx) return false
    val written = exporter.writtenHeight(laid, tape.frame, from, look, FourK, leader) ?: return false
    return written in FourK.heightPx - EncoderAlignmentPx..FourK.heightPx
  }

  override fun estimate(
    tape: Tape,
    included: List<TapePart>,
    look: VhsLook,
    quality: ExportQuality,
    text: OnScreenText,
    leader: Boolean,
  ): Flow<ExportEstimate> =
    flow {
      val from = availability.exportFrom(tape)
      val laid = inputs.found(included, from)
      val estimate = ExportEstimate(laid.map { it.part })
      emit(estimate)
      val bytes = exporter.estimate(laid, tape.frame, from, look, quality, text, leader)
      emit(estimate.copy(bytes = bytes, freeBytes = freeSpace.bytes()))
    }

  override suspend fun request(
    tape: Tape,
    included: List<TapePart>,
    look: VhsLook,
    quality: ExportQuality,
    text: OnScreenText,
    watermark: Boolean,
    leader: Boolean,
  ): ExportRequest? {
    if (included.isEmpty()) return null
    return ExportRequest(
      tape = tape.id,
      name = exportFileName(tape),
      date = tape.shotAt,
      parts = included.toList(),
      frame = tape.frame,
      from = availability.exportFrom(tape),
      look = look,
      quality = quality,
      text = text,
      watermark = watermark,
      leader = leader,
    )
  }
}
