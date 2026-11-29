package com.pocketvcr.core.domain.tape.shelf

import co.touchlab.kermit.Logger
import com.pocketvcr.core.data.settings.SettingsRepository
import com.pocketvcr.core.data.tape.TapeRepository
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.ktx.nullOnFailure
import com.pocketvcr.core.platform.media.metadata.RecordedDateReader
import com.pocketvcr.core.platform.media.metadata.recordedAtOrNull
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private val Log = Logger.withTag("ShelfUpkeep")

/**
 * Sweeps what removed tapes left behind, and reads the recorded date of the tapes stored before tapes had one. Both
 * start with the app and not with the shelf, so a shelf made anew does not sweep away what an Undo offer still keeps.
 */
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
@Inject
internal class DefaultShelfUpkeep(
  private val repository: TapeRepository,
  private val settings: SettingsRepository,
  private val reader: RecordedDateReader,
  private val appScope: CoroutineScope,
) : ShelfUpkeep {
  private var started = false

  override fun start() {
    if (started) return
    started = true
    appScope.launch { repository.sweep() }
    appScope.launch { backfillRecordedDates() }
  }

  private suspend fun backfillRecordedDates() {
    nullOnFailure(Log, "Could not read the recorded dates of the stored tapes") {
      if (settings.stored().recordedDatesRead) return
      repository.tapes
        .first()
        .filter { it.recordedAt == null }
        .forEach { tape ->
          val first = tape.parts.first()
          reader.recordedAtOrNull(first.video)?.let { repository.setRecordedAt(tape.id, first.id, it) }
        }
      settings.update { it.copy(recordedDatesRead = true) }
    }
  }
}
