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
 * state when asked, and a new one cancels the one under way. The pictures are this class's to close: the frame draws
 * the last ones until the picked text has a new one, so the old ones are kept until then.
 */
internal class ExportOptionsPreview(
  private val plan: PlanExport,
  private val previews: PreviewExport,
  private val scope: CoroutineScope,
  private val state: StateFlow<State>,
  private val updateState: ((State) -> State) -> Unit,
) : AutoCloseable {
  private var estimating: Job? = null
  private var previewing: Job? = null

  // The own text's render waiting for the edits to settle, or running.
  private var ownWaiting: Job? = null

  // The pictures in the Model's state, by the text each shows.
  private val shown = mutableMapOf<TextChoice, ExportPreview>()
  private var plainShown: ExportPreview? = null

  // Whether the own text has a picture newer than the render of every choice under way.
  private var ownNewer = false

  // The pictures out of the Model's state that the frame may still draw.
  private val replaced = mutableListOf<Replaced>()

  val drawn = DrawnPictures(::releaseReplaced)

  /**
   * Every choice is rendered when the screen opens, so the preview follows the choice at once. The renders under way
   * stop here, and the pictures on screen stay until the picked text has a new one.
   */
  fun renderPreviews() {
    val tape = state.value.tape ?: return
    val look = state.value.copyLook ?: return
    val included = state.value.included
    stopRenders()
    replace(shown.values + listOfNotNull(plainShown)) { it.copy(previews = emptyMap(), plainPreview = null) }
    shown.clear()
    plainShown = null
    ownNewer = false
    previewing =
      scope.launch {
        val first = state.value.text
        val own = state.value.ownText
        val offered = state.value.texts
        val texts = (listOf(first) + offered.filter { it != first }).map { it.toOnScreenText(tape, own) }
        previews.previews(tape, included, look, texts, state.value.standing.watermarked).collect { preview ->
          when (preview) {
            is ExportPreview.Framed -> {
              val choice = preview.text.toChoice()
              // An edit made while this render ran has a newer own text picture already.
              if (choice == TextChoice.Own && ownNewer) preview.close() else showFramed(choice, preview)
            }
            is ExportPreview.Plain -> {
              replace(listOfNotNull(plainShown)) { it.copy(plainPreview = preview.image) }
              plainShown = preview
              releaseReplaced()
            }
          }
        }
      }
  }

  /**
   * Stops the renders under way, for options that are about to change. The pictures on screen stay.
   */
  fun stopRenders() {
    previewing?.cancel()
    previewing = null
    ownWaiting?.cancel()
    ownWaiting = null
  }

  /**
   * Renders the own text's preview again after [Settle] with no further edit, stopping the one under way. The picture
   * it replaces is kept for as long as the frame may draw it.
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
        previews.previews(tape, included, look, listOf(text), state.value.standing.watermarked).collect { preview ->
          if (preview !is ExportPreview.Framed) {
            preview.close()
            return@collect
          }
          ownNewer = true
          showFramed(TextChoice.Own, preview)
        }
      }
  }

  private fun showFramed(
    choice: TextChoice,
    preview: ExportPreview.Framed,
  ) {
    replace(listOfNotNull(shown.put(choice, preview))) { it.copy(previews = it.previews + (choice to preview.image)) }
    releaseReplaced()
  }

  /**
   * Makes [change], which takes [pictures] out of the Model's state, and keeps them until the screen is done with them.
   */
  private fun replace(
    pictures: List<ExportPreview>,
    change: (State) -> State,
  ) {
    updateState { change(it).copy(pictureRound = it.pictureRound + 1) }
    val round = state.value.pictureRound
    pictures.mapTo(replaced) { Replaced(it, round) }
  }

  /**
   * Closes the pictures that were replaced, once the picked text has a picture and the screen draws them no more. Call
   * it when a picture arrives and when another text is picked.
   */
  fun releaseReplaced() {
    val current = state.value
    if (current.previews[current.text] == null && current.plainPreview == null) return
    val free = replaced.filter { drawn.isFree(it.preview.image, it.round) }
    replaced -= free.toSet()
    free.forEach { it.preview.close() }
  }

  override fun close() {
    stopRenders()
    estimating?.cancel()
    (shown.values + listOfNotNull(plainShown) + replaced.map { it.preview }).forEach(ExportPreview::close)
    shown.clear()
    plainShown = null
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

// [round] is the first state without it.
private class Replaced(
  val preview: ExportPreview,
  val round: Int,
)

private val Settle = 300.milliseconds
