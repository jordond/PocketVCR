package com.pocketvcr.feature.export.domain

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.export.ExportEstimate
import com.pocketvcr.core.domain.export.ExportQuality
import com.pocketvcr.core.domain.export.ExportRequest
import com.pocketvcr.core.domain.export.ExportSources
import com.pocketvcr.core.domain.export.ExportTape
import com.pocketvcr.core.domain.export.OnScreenText
import com.pocketvcr.core.domain.export.PlanExport
import com.pocketvcr.core.domain.export.exportSource
import com.pocketvcr.core.domain.look.VhsLook
import com.pocketvcr.core.domain.settings.SettingsRepository
import com.pocketvcr.core.domain.tape.SettleFrame
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.TapeAvailability
import com.pocketvcr.core.domain.tape.TapePart
import com.pocketvcr.core.platform.files.FreeSpace
import com.pocketvcr.core.platform.media.TapeExporter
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
  private val sources: ExportSources,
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
    val height =
      included
        .takeIf { it.isNotEmpty() }
        ?.let { exporter.frameHeight(sources.found(it, tape.exportSource()), tape.frame, tape.exportSource(), look) }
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
      val laid = sources.found(included, tape.exportSource())
      val estimate = ExportEstimate(laid.map { it.part })
      emit(estimate)
      val bytes = exporter.estimate(laid, tape.frame, tape.exportSource(), look, quality, text)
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
      source = tape.exportSource(),
      look = look,
      quality = quality,
      text = text,
      watermark = watermark,
    )
  }
}
