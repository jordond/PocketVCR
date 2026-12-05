package com.pocketvcr.feature.export.ui

import com.pocketvcr.core.data.analytics.Analytics
import com.pocketvcr.core.domain.export.ExportSession
import com.pocketvcr.core.domain.review.ReviewPrompter
import com.pocketvcr.core.model.analytics.AnalyticsEvent
import com.pocketvcr.core.platform.export.SaveDestination
import com.pocketvcr.core.platform.export.SaveOutcome
import com.pocketvcr.feature.export.ui.ExportModel.Event
import com.pocketvcr.feature.export.ui.ExportModel.State
import kotlinx.coroutines.flow.StateFlow

// A save is reading the finished file, which must stay until it reports, and the screen may be left meanwhile.
private enum class SaveStage { None, Saving, LeftWhileSaving }

// Destinations where a saved copy counts as kept. Nothing says what a share, a story or a browser's download became.
private val KeptDestinations = setOf(SaveDestination.Gallery, SaveDestination.File)

/**
 * Hands the finished file to the screen to save, counts what came of it, and discards the file once it is no longer
 * read: on leaving, or when a save still reading it on leaving reports.
 */
internal class ExportSaving(
  private val session: ExportSession,
  private val reviews: ReviewPrompter,
  private val analytics: Analytics,
  private val state: StateFlow<State>,
  private val updateState: ((State) -> State) -> Unit,
  private val emit: (Event) -> Unit,
) {
  private var stage = SaveStage.None

  /**
   * The screen does the platform's save: it gets the file in [Event.Save] and must report what came of it to [saved],
   * which is what lets a file left mid-save be discarded.
   */
  fun save(destination: SaveDestination) {
    val done = state.value.step as? ExportStep.Done ?: return
    if (destination == SaveDestination.Story && done.storyLimit != null) return
    stage = SaveStage.Saving
    emit(Event.Save(done.output, done.name, destination))
  }

  fun saved(
    destination: SaveDestination,
    result: SaveOutcome,
  ) {
    val left = stage == SaveStage.LeftWhileSaving
    stage = SaveStage.None
    if (result == SaveOutcome.Saved) {
      if (destination == SaveDestination.Gallery) updateState { it.copy(savedOutput = it.finishedOutput) }
      analytics.track(
        when (destination) {
          SaveDestination.Share -> AnalyticsEvent.CopyShared
          SaveDestination.Story -> AnalyticsEvent.CopyStoried
          SaveDestination.Gallery, SaveDestination.File, SaveDestination.Download -> AnalyticsEvent.CopySaved
        },
      )
      if (destination in KeptDestinations) reviews.onCopySaved(onScreen = !left)
    }
    emit(Event.Saved(destination, result))
    if (left) session.discard()
  }

  /**
   * Leaving mid-export only leaves: the export goes on. A save may still be reading the file
   * then, so it is discarded when that save reports, or by the next export or the launch sweep.
   */
  fun back() {
    if (state.value.step.holdsAFile) {
      if (stage == SaveStage.Saving) stage = SaveStage.LeftWhileSaving else session.discard()
    }
    reviews.onExportClosed()
    emit(Event.Close)
  }
}
