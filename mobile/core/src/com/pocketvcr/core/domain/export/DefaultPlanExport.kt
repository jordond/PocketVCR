package com.pocketvcr.core.domain.export

import com.pocketvcr.core.data.settings.SettingsRepository
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.tape.play.SettleFrame
import com.pocketvcr.core.domain.tape.play.TapeAvailability
import com.pocketvcr.core.model.export.ExportEstimate
import com.pocketvcr.core.model.export.ExportQuality
import com.pocketvcr.core.model.export.ExportRequest
import com.pocketvcr.core.model.export.ExportTape
import com.pocketvcr.core.model.export.OnScreenText
import com.pocketvcr.core.model.export.exportFileName
import com.pocketvcr.core.model.export.exportFrom
import com.pocketvcr.core.model.look.VhsLook
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.TapePart
import com.pocketvcr.core.platform.media.TapeExporter
import com.pocketvcr.core.platform.storage.FreeSpace
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

@ContributesBinding(AppScope::class)
@Inject
internal class DefaultPlanExport(
  private val settleFrame: SettleFrame,
  private val availability: TapeAvailability,
  private val settings: SettingsRepository,
  private val inputs: ExportInputs,
  private val exporter: TapeExporter,
  private val freeSpace: FreeSpace,
) : PlanExport {
  override suspend fun settle(stored: Tape): ExportTape {
    val tape = settleFrame(stored)
    return ExportTape(tape, availability.lost(tape).gone)
  }

  override suspend fun qualities(
    tape: Tape,
    included: List<TapePart>,
  ): List<ExportQuality> {
    val look = tape.look ?: settings.settings.value.defaultLook()
    val from = tape.exportFrom()
    val height =
      included
        .takeIf { it.isNotEmpty() }
        ?.let { exporter.frameHeight(inputs.found(it, from), tape.frame, from, look) }
        ?: return ExportQuality.entries
    return ExportQuality.entries.filter { it.heightPx <= height }.ifEmpty { listOf(ExportQuality.entries.first()) }
  }

  override fun estimate(
    tape: Tape,
    included: List<TapePart>,
    look: VhsLook,
    quality: ExportQuality,
    text: OnScreenText,
  ): Flow<ExportEstimate> =
    flow {
      val from = tape.exportFrom()
      val laid = inputs.found(included, from)
      val estimate = ExportEstimate(laid.map { it.part })
      emit(estimate)
      val bytes = exporter.estimate(laid, tape.frame, from, look, quality, text)
      emit(estimate.copy(bytes = bytes, freeBytes = freeSpace.bytes()))
    }

  override fun request(
    tape: Tape,
    included: List<TapePart>,
    look: VhsLook,
    quality: ExportQuality,
    text: OnScreenText,
    watermark: Boolean,
  ): ExportRequest? {
    if (included.isEmpty()) return null
    return ExportRequest(
      tape = tape.id,
      name = exportFileName(tape),
      date = tape.shotAt,
      parts = included.toList(),
      frame = tape.frame,
      from = tape.exportFrom(),
      look = look,
      quality = quality,
      text = text,
      watermark = watermark,
    )
  }
}
