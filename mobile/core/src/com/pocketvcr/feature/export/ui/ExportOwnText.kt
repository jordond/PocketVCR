package com.pocketvcr.feature.export.ui

import com.pocketvcr.core.data.settings.SettingsRepository
import com.pocketvcr.core.model.export.ClockField
import com.pocketvcr.core.model.export.OwnText
import com.pocketvcr.core.model.export.OwnTitle
import com.pocketvcr.core.model.export.step
import com.pocketvcr.core.model.membership.allowsOwnText
import com.pocketvcr.feature.export.ui.ExportModel.State
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

/**
 * Edits the own text on the options, renders its preview again and remembers it for the next copy once the edits
 * stop. The remembering runs in [appScope], so an edit made just before leaving is still kept. Text never changes a
 * copy's size, so the estimate is left alone.
 */
internal class ExportOwnText(
  private val settings: SettingsRepository,
  private val appScope: CoroutineScope,
  private val preview: ExportOptionsPreview,
  private val state: StateFlow<State>,
  private val updateState: ((State) -> State) -> Unit,
) {
  private var remembering: Job? = null

  // Whether the clock was ever set, so a date filled in from this tape is not remembered for the next one.
  private var clockSet = false

  /**
   * Takes the own text the screen opens with, before its date is filled in from the tape.
   */
  fun opened(own: OwnText?) {
    clockSet = own?.at != null
  }

  fun setTitle(title: String) = edit { it.copy(title = OwnTitle.typing(title).ifEmpty { null }) }

  fun stepClock(
    field: ClockField,
    by: Int,
  ) = edit { own ->
    clockSet = true
    own.copy(at = own.at?.step(field, by))
  }

  fun setShowsDate(on: Boolean) = edit { it.copy(showsDate = on) }

  private fun edit(change: (OwnText) -> OwnText) {
    val before = state.value
    if (before.step !is ExportStep.Options || !before.standing.allowsOwnText) return
    val own = change(before.ownText)
    if (own == before.ownText) return
    updateState { it.copy(ownText = own) }
    preview.renderOwn()
    remembering?.cancel()
    val kept = own.copy(at = own.at.takeIf { clockSet })
    remembering =
      appScope.launch {
        delay(Settle)
        settings.update { it.copy(ownText = kept) }
      }
  }

  private companion object {
    val Settle = 300.milliseconds
  }
}
