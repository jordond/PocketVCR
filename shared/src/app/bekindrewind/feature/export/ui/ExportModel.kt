package app.bekindrewind.feature.export.ui

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.bekindrewind.core.di.AppScope
import app.bekindrewind.core.domain.export.ExportRequest
import app.bekindrewind.core.domain.export.ExportSession
import app.bekindrewind.core.domain.export.ExportState
import app.bekindrewind.core.domain.look.PictureShape
import app.bekindrewind.core.domain.look.VhsLook
import app.bekindrewind.core.domain.settings.SettingsRepository
import app.bekindrewind.core.domain.tape.Tape
import app.bekindrewind.core.domain.tape.TapeId
import app.bekindrewind.core.domain.tape.TapeRepository
import app.bekindrewind.core.domain.tape.VideoRef
import app.bekindrewind.core.platform.files.Destination
import app.bekindrewind.core.platform.files.FreeSpace
import app.bekindrewind.core.platform.files.SaveResult
import app.bekindrewind.core.platform.media.ExportQuality
import app.bekindrewind.core.platform.media.MediaError
import app.bekindrewind.core.platform.media.OnScreenText
import app.bekindrewind.core.platform.media.ProbeOutcome
import app.bekindrewind.core.platform.media.TapeExporter
import app.bekindrewind.core.platform.media.VideoProber
import dev.stateholder.extensions.viewmodel.UiStateViewModel
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.time.Duration

/** The on-screen text choices of an export. */
internal enum class TextChoice { Off, PlayAndCounter, DateStamp }

/** Exports one tape (screens.md section 9). The export itself belongs to [ExportSession]. */
@Inject
@ContributesIntoMap(AppScope::class, binding<ViewModel>())
@ViewModelKey
internal class ExportModel(
  private val repository: TapeRepository,
  private val prober: VideoProber,
  private val settings: SettingsRepository,
  private val exporter: TapeExporter,
  private val freeSpace: FreeSpace,
  private val session: ExportSession,
) : UiStateViewModel<ExportModel.State, ExportModel.Event>(State()) {
  private var opened: TapeId? = null
  private var estimating: Job? = null
  private var saving = false
  private var left = false

  init {
    session.state.mergeState { state, export ->
      state.copy(export = export, confirmCancel = state.confirmCancel && export is ExportState.Running)
    }
  }

  fun open(id: TapeId) {
    if (opened == id) return
    opened = id
    viewModelScope.launch {
      val tape = repository.tape(id).first()
      if (tape == null) {
        emit(Event.Close)
        return@launch
      }
      val offered = offeredQualities(prober.probe(tape.video))
      val look = tape.look ?: settings.settings.value.defaultLook()
      updateState { it.copy(tape = tape, look = look, offered = offered, quality = offered.last()) }
      estimate()
    }
  }

  fun askCancel() = updateState { it.copy(confirmCancel = true) }

  fun dismissCancel() = updateState { it.copy(confirmCancel = false) }

  fun confirmCancel() = session.cancel()

  /** A save is under way, so the file must stay until it reports. */
  fun save() {
    saving = true
  }

  fun saved(
    destination: Destination,
    result: SaveResult,
  ) {
    saving = false
    emit(Event.Saved(destination, result))
    if (left) session.discard()
  }

  /**
   * Leaving mid-export only leaves: the export goes on. A save may still be reading the file
   * then, so it is discarded when that save reports, or by the next export or the launch sweep.
   */
  fun back() {
    if (state.value.step.holdsAFile) {
      if (saving) left = true else session.discard()
    }
    emit(Event.Close)
  }

  fun setQuality(quality: ExportQuality) {
    if (quality !in state.value.offered) return
    updateState { it.copy(quality = quality) }
    estimate()
  }

  fun setText(text: TextChoice) {
    updateState { it.copy(text = text) }
    estimate()
  }

  fun start() {
    if ((state.value.step as? Step.Options)?.canStart != true) return
    request()?.let(session::start)
  }

  fun retry() {
    val request = request() ?: return
    session.discard()
    session.start(request)
  }

  private fun request(): ExportRequest? {
    val state = state.value
    val tape = state.tape ?: return null
    return ExportRequest(
      tape = tape.id,
      name = exportFileName(tape),
      video = tape.video,
      look = state.look ?: return null,
      quality = state.quality,
      text = state.onScreenText(tape),
    )
  }

  private fun estimate() {
    val state = state.value
    val tape = state.tape ?: return
    val look = state.look ?: return
    estimating?.cancel()
    updateState { it.copy(estimate = null, freeBytes = null) }
    estimating =
      viewModelScope.launch {
        val bytes = exporter.estimate(tape.video, look, state.quality, state.onScreenText(tape))
        updateState { it.copy(estimate = bytes, freeBytes = freeSpace.bytes()) }
      }
  }

  private fun offeredQualities(outcome: ProbeOutcome): List<ExportQuality> {
    val sourceHeight = (outcome as? ProbeOutcome.Playable)?.info?.displaySize?.height ?: return ExportQuality.entries
    return ExportQuality.entries.filter { it.heightPx <= sourceHeight }.ifEmpty {
      listOf(
        ExportQuality.entries.first(),
      )
    }
  }

  private fun State.onScreenText(tape: Tape): OnScreenText =
    when (text) {
      TextChoice.Off -> OnScreenText.Off
      TextChoice.PlayAndCounter -> OnScreenText.PlayAndCounter
      TextChoice.DateStamp -> OnScreenText.DateStamp(tape.addedAt)
    }

  @Immutable
  internal sealed interface Step {
    val holdsAFile: Boolean
      get() = false

    data class Options(
      val quality: ExportQuality,
      val shape: PictureShape,
      val offered: List<ExportQuality>,
      val text: TextChoice,
      val estimateBytes: Long?,
      /** Null when the estimate or the free space is not known. */
      val enoughSpace: Boolean?,
      val anotherTapeExporting: Boolean,
    ) : Step {
      val canStart: Boolean
        get() = !anotherTapeExporting && enoughSpace != false
    }

    data class Progress(
      val fraction: Float,
      val remaining: Duration?,
      val confirmCancel: Boolean,
    ) : Step

    data class Done(
      val output: VideoRef,
      val name: String,
    ) : Step {
      override val holdsAFile: Boolean = true
    }

    data class Failed(
      val error: MediaError,
    ) : Step {
      override val holdsAFile: Boolean = true
    }
  }

  @Immutable
  internal data class State(
    /** Null until it is loaded. */
    val tape: Tape? = null,
    /** The tape's look, or the default for a tape that has none. */
    val look: VhsLook? = null,
    val offered: List<ExportQuality> = emptyList(),
    val quality: ExportQuality = ExportQuality.P1080,
    val text: TextChoice = TextChoice.Off,
    val estimate: Long? = null,
    val freeBytes: Long? = null,
    val export: ExportState = ExportState.Idle,
    val confirmCancel: Boolean = false,
  ) {
    val step: Step
      get() {
        val mine = tape?.id
        return when {
          export is ExportState.Running && export.tape == mine -> {
            Step.Progress(export.fraction, export.remaining, confirmCancel)
          }
          export is ExportState.Finished && export.tape == mine -> {
            Step.Done(export.output, export.name)
          }
          export is ExportState.Failed && export.tape == mine -> {
            Step.Failed(export.error)
          }
          else -> {
            Step.Options(
              quality = quality,
              shape = look?.shape ?: PictureShape.Original,
              offered = offered,
              text = text,
              estimateBytes = estimate,
              enoughSpace = if (estimate != null && freeBytes != null) estimate <= freeBytes else null,
              anotherTapeExporting = export is ExportState.Running,
            )
          }
        }
      }
  }

  internal sealed interface Event {
    data object Close : Event

    data class Saved(
      val destination: Destination,
      val result: SaveResult,
    ) : Event
  }
}
