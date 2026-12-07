package com.pocketvcr.feature.export.ui

import com.pocketvcr.core.domain.export.PlanExport
import com.pocketvcr.core.domain.export.PreviewExport
import com.pocketvcr.core.model.export.ExportPreview
import com.pocketvcr.core.model.membership.watermarked
import com.pocketvcr.feature.export.ui.ExportModel.State
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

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

  // The own text's render whose picture is on screen, and the one waiting to replace it.
  private var ownShown: Job? = null
  private var ownWaiting: Job? = null

  // The renders whose pictures the frame may still draw, kept until the picked text has a newer picture.
  private val replaced = mutableListOf<Job>()

  // Counts the renders of every choice, so one that was replaced while it ran shows no picture.
  private var rounds = 0

  /**
   * Every choice is rendered when the screen opens, so the preview follows the choice at once. The frame draws the
   * last picture until the picked text has a new one, so the renders before this one are cancelled only then: a
   * cancelled render closes its pictures.
   */
  fun renderPreviews() {
    val tape = state.value.tape ?: return
    val look = state.value.copyLook ?: return
    val included = state.value.included
    replaceShown()
    updateState { it.copy(previews = emptyMap(), plainPreview = null) }
    val round = ++rounds
    previewing =
      scope.launch {
        val first = state.value.text
        val own = state.value.ownText
        val offered = state.value.texts
        val texts = (listOf(first) + offered.filter { it != first }).map { it.toOnScreenText(tape, own) }
        previews.previews(tape, included, look, texts, state.value.standing.watermarked).collect { preview ->
          if (round != rounds) return@collect
          when (preview) {
            is ExportPreview.Framed -> {
              val choice = preview.text.toChoice()
              // An edit made while this render ran has a newer own text picture already.
              if (choice != TextChoice.Own || ownShown == null) {
                updateState { it.copy(previews = it.previews + (choice to preview.image)) }
              }
            }
            is ExportPreview.Plain -> {
              updateState { it.copy(plainPreview = preview.image) }
            }
          }
          releaseReplaced()
        }
      }
  }

  /**
   * Renders the own text's preview again after [Settle] with no further edit. Replaces the picture on screen before
   * cancelling the render that made it: a cancelled render closes its pictures.
   */
  fun renderOwn() {
    val tape = state.value.tape ?: return
    val look = state.value.copyLook ?: return
    val included = state.value.included
    ownWaiting?.cancel()
    ownWaiting =
      scope.launch {
        delay(Settle)
        val text = TextChoice.Own.toOnScreenText(tape, state.value.ownText)
        val mine = coroutineContext[Job]
        previews.previews(tape, included, look, listOf(text), state.value.standing.watermarked).collect { preview ->
          if (preview !is ExportPreview.Framed) return@collect
          updateState { it.copy(previews = it.previews + (TextChoice.Own to preview.image)) }
          val before = ownShown
          ownShown = mine
          ownWaiting = null
          before?.cancel()
        }
      }
  }

  private fun replaceShown() {
    ownWaiting?.cancel()
    replaced += listOfNotNull(previewing, ownShown)
    previewing = null
    ownWaiting = null
    ownShown = null
  }

  /**
   * Cancels the renders that were replaced, once the picture the frame shows for the picked text is a new one. Call
   * it when a picture arrives and when another text is picked.
   */
  fun releaseReplaced() {
    val shown = state.value
    if (shown.previews[shown.text] == null && shown.plainPreview == null) return
    replaced.forEach(Job::cancel)
    replaced.clear()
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
        val text = state.text.toOnScreenText(tape, state.ownText)
        plan.estimate(tape, included, look, state.quality, text, state.leader).collect { estimate ->
          updateState { it.copy(laid = estimate.laid, estimate = estimate.bytes, freeBytes = estimate.freeBytes) }
        }
      }
  }
}

private val Settle = 300.milliseconds
