package com.pocketvcr.feature.export.ui

import com.pocketvcr.core.domain.export.PlanExport
import com.pocketvcr.core.domain.export.PreviewExport
import com.pocketvcr.core.model.export.ExportPreview
import com.pocketvcr.core.model.membership.watermarked
import com.pocketvcr.feature.export.ui.ExportModel.State
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * Makes the size estimate and the previews of the file the options would make. Each is made again from the Model's
 * state when asked, and a new one cancels the one under way.
 */
internal class ExportOptionsPreview(
  private val plan: PlanExport,
  private val previews: PreviewExport,
  private val scope: CoroutineScope,
  private val state: StateFlow<State>,
  private val updateState: ((State) -> State) -> Unit,
) {
  private var estimating: Job? = null
  private var previewing: Job? = null

  /**
   * Every choice is rendered when the screen opens, so the preview follows the choice at once.
   */
  fun renderPreviews() {
    val tape = state.value.tape ?: return
    val look = state.value.copyLook ?: return
    val included = state.value.included
    previewing?.cancel()
    updateState { it.copy(previews = emptyMap(), plainPreview = null) }
    previewing =
      scope.launch {
        val first = state.value.text
        val texts = (listOf(first) + TextChoice.entries.filter { it != first }).map { it.toOnScreenText(tape) }
        previews.previews(tape, included, look, texts, state.value.standing.watermarked).collect { preview ->
          when (preview) {
            is ExportPreview.Framed -> {
              updateState { it.copy(previews = it.previews + (preview.text.toChoice() to preview.image)) }
            }
            is ExportPreview.Plain -> {
              updateState { it.copy(plainPreview = preview.image) }
            }
          }
        }
      }
  }

  fun estimate() {
    val state = state.value
    val tape = state.tape ?: return
    val look = state.copyLook ?: return
    val included = state.included
    estimating?.cancel()
    updateState { it.copy(estimate = null, freeBytes = null, laid = null) }
    if (included.isEmpty()) return
    estimating =
      scope.launch {
        val text = state.text.toOnScreenText(tape)
        plan.estimate(tape, included, look, state.quality, text, state.leaderSent).collect { estimate ->
          updateState { it.copy(laid = estimate.laid, estimate = estimate.bytes, freeBytes = estimate.freeBytes) }
        }
      }
  }
}
