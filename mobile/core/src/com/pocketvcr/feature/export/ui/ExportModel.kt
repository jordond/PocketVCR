package com.pocketvcr.feature.export.ui

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.viewModelScope
import com.pocketvcr.core.data.analytics.Analytics
import com.pocketvcr.core.data.membership.MembershipRepository
import com.pocketvcr.core.data.settings.SettingsRepository
import com.pocketvcr.core.data.tape.TapeRepository
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.config.ReadDisplay
import com.pocketvcr.core.domain.export.ExportSession
import com.pocketvcr.core.domain.export.PlanExport
import com.pocketvcr.core.domain.export.PreviewExport
import com.pocketvcr.core.domain.membership.GateRequests
import com.pocketvcr.core.domain.review.ReviewPrompter
import com.pocketvcr.core.model.analytics.AnalyticsEvent
import com.pocketvcr.core.model.analytics.StoreDoor
import com.pocketvcr.core.model.config.Placement
import com.pocketvcr.core.model.config.PlacementShown
import com.pocketvcr.core.model.config.PromoId
import com.pocketvcr.core.model.config.StoreTarget
import com.pocketvcr.core.model.config.item
import com.pocketvcr.core.model.config.shown
import com.pocketvcr.core.model.export.ClockField
import com.pocketvcr.core.model.export.ExportQuality
import com.pocketvcr.core.model.export.ExportRequest
import com.pocketvcr.core.model.export.ExportState
import com.pocketvcr.core.model.export.OnScreenText
import com.pocketvcr.core.model.export.OwnText
import com.pocketvcr.core.model.export.OwnTitle
import com.pocketvcr.core.model.export.step
import com.pocketvcr.core.model.look.PictureShape
import com.pocketvcr.core.model.look.VhsLook
import com.pocketvcr.core.model.look.WideTube
import com.pocketvcr.core.model.membership.Gate
import com.pocketvcr.core.model.membership.Standing
import com.pocketvcr.core.model.membership.allows
import com.pocketvcr.core.model.membership.allowsOwnText
import com.pocketvcr.core.model.membership.watermarked
import com.pocketvcr.core.model.store.StorePrices
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.TapePart
import com.pocketvcr.core.model.tape.runtime
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.export.SaveDestination
import com.pocketvcr.core.platform.export.SaveOutcome
import com.pocketvcr.core.platform.share.StoryLimit
import dev.stateholder.extensions.viewmodel.UiStateViewModel
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactoryKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

// A save is reading the finished file, which must stay until it reports, and the screen may be left meanwhile.
private enum class SaveStage { None, Saving, LeftWhileSaving }

// Destinations where a saved copy counts as kept. Nothing says what a share, a story or a browser's download became.
private val KeptDestinations = setOf(SaveDestination.Gallery, SaveDestination.File)

@AssistedInject
internal class ExportModel(
  @Assisted tape: TapeId,
  private val repository: TapeRepository,
  private val settings: SettingsRepository,
  private val session: ExportSession,
  private val membership: MembershipRepository,
  private val plan: PlanExport,
  previews: PreviewExport,
  private val readDisplay: ReadDisplay,
  private val reviews: ReviewPrompter,
  private val analytics: Analytics,
  private val gates: GateRequests,
  private val appScope: CoroutineScope,
) : UiStateViewModel<ExportModel.State, ExportModel.Event>(
    State(standing = membership.standing.value, storeOpen = membership.storeOpen),
  ) {
  private var saving = SaveStage.None
  private var promoCounted: PromoId? = null
  private val optionsPreview = ExportOptionsPreview(plan, previews, viewModelScope, state, ::updateState)

  private var laidOut: List<TapePart>? = null
  private var shaping: Job? = null

  // Whether [shaping] is a shape's: its qualities, estimate and previews are all still to be read.
  private var reshaping = false

  // The quality the customer picked, which a shape that cannot offer it does not make them lose.
  private var chosenQuality: ExportQuality? = null

  private var remembering: Job? = null

  // Whether the clock was ever set, so a date filled in from this tape is not remembered for the next one.
  private var clockSet = false

  // Whether a part is ready is not what a copy is made of, and a copy made for the export itself must not redo the estimate.
  private fun asLaid(part: TapePart) = part.copy(ready = true)

  init {
    session.state.mergeState { state, export ->
      state.copy(
        export = export,
        confirmCancel = state.confirmCancel && export is ExportState.Running,
        // The quality on the options can change under a copy, by a join or a refund, and is the default on a reopen.
        madeAt = if (export == ExportState.Idle) null else session.request?.quality ?: state.madeAt,
        madeWithLeader = if (export == ExportState.Idle) false else session.request?.leader ?: state.madeWithLeader,
      )
    }
    viewModelScope.launch { membership.standing.collect(::follow) }
    viewModelScope.launch {
      // The offer goes when the customer joins, and follows a new document and the store's prices. The
      // clock is read again when a copy is done, as the screen may have been open since before a promo began.
      val done = session.state.map { it is ExportState.Finished }.distinctUntilChanged()
      readDisplay(done.map {}).collect { reading ->
        val offer = reading?.store?.shown(Placement.CopyReady, reading.facts)
        updateState { it.copy(offer = offer, prices = reading?.facts?.prices) }
      }
    }
    open(tape)
  }

  /**
   * The standing can change while the screen is open, by a purchase from the members-only sheet.
   * The locks follow it, the quality that was wanted is taken and kept as the customer's pick, and
   * the previews are made again with or without the watermark.
   */
  private fun follow(standing: Standing) {
    val before = state.value
    if (before.standing == standing) return
    val taken = before.wanted.quality?.takeIf { it in before.choosable && standing.allows(it) }
    // A shape picked later asks for the chosen quality again, and without this it would fall back to the default.
    if (taken != null) chosenQuality = taken
    // A refund takes the pick with it, or the next shape would bring a locked quality back for a guest.
    if (chosenQuality?.let(standing::allows) == false) chosenQuality = null
    val quality =
      taken
        ?: before.quality.takeIf(standing::allows)
        ?: before.offered.defaultFor(standing)
        ?: before.quality
    val text =
      when {
        before.wanted.ownText && standing.allowsOwnText -> TextChoice.Own
        before.text == TextChoice.Own && !standing.allowsOwnText -> TextChoice.Off
        else -> before.text
      }
    updateState { it.copy(standing = standing, quality = quality, text = text, wanted = Wanted()) }
    if (before.tape == null) return
    if (quality != before.quality || text != before.text) optionsPreview.estimate()
    if (standing.watermarked != before.standing.watermarked) optionsPreview.renderPreviews()
  }

  private fun open(id: TapeId) {
    viewModelScope.launch {
      val tapes = repository.tape(id)
      val tape = tapes.first()
      if (tape == null) {
        emit(Event.Close)
        return@launch
      }
      val look = tape.look ?: settings.settings.value.defaultLook()
      val asked = session.request?.takeIf { it.tape == id && session.state.value != ExportState.Idle }
      // The defaults stand in until the stored settings are read, and the switch may have been turned off.
      val stored = settings.stored()
      val leader = asked?.leader ?: stored.tapeLeader
      val own = (asked?.text as? OnScreenText.Own)?.text ?: stored.ownText
      clockSet = own?.at != null
      updateState {
        it.copy(
          look = look,
          shape = asked?.look?.shape ?: it.shape,
          text = asked?.text?.toChoice() ?: it.text,
          leader = leader,
          ownText = own.orStartOf(tape),
        )
      }
      settle(tape, asked?.quality)
      // The label maker renames the tape while this screen is under it.
      tapes.filterNotNull().collect { latest -> settle(latest, asked = null) }
    }
  }

  private suspend fun settle(
    stored: Tape,
    asked: ExportQuality?,
  ) {
    val (tape, missing) = plan.settle(stored)
    updateState { it.copy(tape = tape, missing = missing) }
    val included = tape.parts.filter { it.id !in missing }
    if (included.map(::asLaid) == laidOut) return
    val first = laidOut == null
    laidOut = included.map(::asLaid)
    offer(tape, included) { asked ?: it.quality.takeIf { !first } }
    optionsPreview.estimate()
    optionsPreview.renderPreviews()
  }

  // The qualities stop at the height of the copy's frame, which the picked shape cuts, so they are read with it.
  private suspend fun offer(
    tape: Tape,
    included: List<TapePart>,
    wanted: (State) -> ExportQuality?,
  ) {
    val offered = plan.qualities(tape.copy(look = state.value.copyLook), included, state.value.leader)
    updateState {
      val kept = wanted(it)?.takeIf { quality -> quality in offered && it.standing.allows(quality) }
      it.copy(offered = offered, quality = kept ?: offered.defaultFor(it.standing) ?: offered.last())
    }
  }

  /**
   * The file is written under the tape's name, so the label can be changed only until the copy is started.
   */
  fun rename() {
    val tape = state.value.tape ?: return
    if (state.value.step is ExportStep.Options) emit(Event.Rename(tape.id))
  }

  fun askCancel() = updateState { it.copy(confirmCancel = true) }

  fun dismissCancel() = updateState { it.copy(confirmCancel = false) }

  fun confirmCancel() = session.cancel()

  /**
   * The screen does the platform's save: it gets the file in [Event.Save] and must report what came of it to [saved],
   * which is what lets a file left mid-save be discarded.
   */
  fun save(destination: SaveDestination) {
    val done = state.value.step as? ExportStep.Done ?: return
    if (destination == SaveDestination.Story && done.storyLimit != null) return
    saving = SaveStage.Saving
    emit(Event.Save(done.output, done.name, destination))
  }

  fun saved(
    destination: SaveDestination,
    result: SaveOutcome,
  ) {
    val left = saving == SaveStage.LeftWhileSaving
    saving = SaveStage.None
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
      if (saving == SaveStage.Saving) saving = SaveStage.LeftWhileSaving else session.discard()
    }
    reviews.onExportClosed()
    emit(Event.Close)
  }

  fun setQuality(quality: ExportQuality) {
    if (quality !in state.value.choosable) return
    if (quality in state.value.locked) {
      updateState { it.copy(wanted = it.wanted.copy(quality = quality)) }
      gates.request(Gate.Quality)
      return
    }
    chosenQuality = quality
    updateState { it.copy(quality = quality, wanted = it.wanted.copy(quality = null)) }
    optionsPreview.estimate()
  }

  /**
   * Cuts this copy to [shape]. The tape keeps its own look: a copy made tall for a story does not turn the tape.
   */
  fun setShape(shape: PictureShape) {
    val before = state.value
    val tape = before.tape ?: return
    if (before.step !is ExportStep.Options || shape == before.copyLook?.shape) return
    updateState { it.copy(shape = shape) }
    reshape(tape, before.included)
  }

  // A pick made before the last one's qualities are read takes its place, so they are never those of an older shape.
  private fun reshape(
    tape: Tape,
    included: List<TapePart>,
  ) {
    shaping?.cancel()
    reshaping = true
    shaping =
      viewModelScope.launch {
        // The quality that was chosen comes back when a shape offers it again, and with none chosen the default does.
        offer(tape, included) { chosenQuality }
        optionsPreview.estimate()
        optionsPreview.renderPreviews()
        reshaping = false
      }
  }

  fun askAboutWatermark() {
    if (state.value.askAboutWatermark) gates.request(Gate.Watermark)
  }

  fun offerInView() {
    val promo = state.value.promoted ?: return
    if (promo == promoCounted) return
    promoCounted = promo
    analytics.track(AnalyticsEvent.PromoShown(promo.value, Placement.CopyReady.key))
  }

  fun openOffer() {
    if (state.value.step !is ExportStep.Done) return
    val offer = state.value.offer ?: return
    if (offer is PlacementShown.Promoted) {
      analytics.track(
        AnalyticsEvent.PromoTapped(offer.promo.value, Placement.CopyReady.key),
      )
    }
    analytics.track(AnalyticsEvent.StoreOpened(StoreDoor.DoneOffer))
    emit(Event.OpenOffer(offer.target))
  }

  fun setText(text: TextChoice) {
    val before = state.value
    if (text !in before.texts) return
    if (text in before.lockedTexts) {
      updateState { it.copy(wanted = it.wanted.copy(ownText = true)) }
      gates.request(Gate.Text)
      return
    }
    updateState { it.copy(text = text, wanted = it.wanted.copy(ownText = false)) }
    optionsPreview.estimate()
  }

  fun setOwnTitle(title: String) = editOwn { it.copy(title = OwnTitle.typing(title).ifEmpty { null }) }

  fun stepOwnClock(
    field: ClockField,
    by: Int,
  ) = editOwn { own ->
    clockSet = true
    own.copy(at = own.at?.step(field, by))
  }

  fun setOwnShowsDate(on: Boolean) = editOwn { it.copy(showsDate = on) }

  /**
   * Remembers the own text for the next copy and renders its preview again once the edits stop. Text never changes
   * a copy's size, so the estimate is left alone.
   */
  private fun editOwn(edit: (OwnText) -> OwnText) {
    val before = state.value
    if (before.step !is ExportStep.Options || !before.standing.allowsOwnText) return
    val own = edit(before.ownText)
    if (own == before.ownText) return
    updateState { it.copy(ownText = own) }
    optionsPreview.renderOwn()
    remembering?.cancel()
    val kept = own.copy(at = own.at.takeIf { clockSet })
    // Outlives the screen, so an edit made just before leaving is still remembered.
    remembering =
      appScope.launch {
        delay(OwnTextSettle)
        settings.update { it.copy(ownText = kept) }
      }
  }

  /** Remembers the switch for the next copy. The qualities are read again, as the 4K check composes the leader too. */
  fun setLeader(on: Boolean) {
    val before = state.value
    val tape = before.tape ?: return
    if (before.step !is ExportStep.Options || on == before.leader) return
    updateState { it.copy(leader = on) }
    viewModelScope.launch { settings.update { it.copy(tapeLeader = on) } }
    // A shape picked a moment ago is read again with the switch, previews and all.
    if (reshaping) return reshape(tape, before.included)
    optionsPreview.estimate()
    shaping?.cancel()
    shaping =
      viewModelScope.launch {
        val quality = state.value.quality
        offer(tape, before.included) { chosenQuality ?: it.quality }
        if (state.value.quality != quality) optionsPreview.estimate()
      }
  }

  fun start() {
    if ((state.value.step as? ExportStep.Options)?.canStart != true) return
    // A new copy of the same name takes the last one's place, and is not in the gallery.
    updateState { it.copy(savedOutput = null) }
    viewModelScope.launch { request()?.let(session::start) }
  }

  fun retry() {
    updateState { it.copy(savedOutput = null) }
    viewModelScope.launch {
      val request = request()
      if (request == null) {
        session.discard()
        return@launch
      }
      session.discard()
      session.start(request)
    }
  }

  // The videos that are gone are read again now, so one deleted while the screen was open is left out.
  private suspend fun request(): ExportRequest? {
    state.value.tape?.let { settle(it, asked = null) }
    val state = state.value
    val tape = state.tape ?: return null
    val look = state.copyLook ?: return null
    return plan.request(
      tape,
      state.included,
      look,
      state.quality,
      state.onScreenText(tape),
      state.standing.watermarked,
      state.leader,
    )
  }

  // A customer who is not a member never gets own text, whatever the screen holds, as the watermark is decided here.
  private fun State.onScreenText(tape: Tape): OnScreenText =
    if (text == TextChoice.Own && (!standing.allowsOwnText || ownText.drawsNothing)) {
      OnScreenText.Off
    } else {
      text.toOnScreenText(tape, ownText)
    }

  @Immutable
  internal data class State(
    val tape: Tape? = null,
    val look: VhsLook? = null,
    /**
     * The shape picked for this copy. Null until one is, and the tape's look decides.
     */
    val shape: PictureShape? = null,
    val offered: List<ExportQuality> = emptyList(),
    val quality: ExportQuality = ExportQuality.P1080,
    val text: TextChoice = TextChoice.Off,
    /**
     * The title and date for [TextChoice.Own], as last set. The date is filled in once the tape is read.
     */
    val ownText: OwnText = OwnText(),
    /** The switch: as stored, or as a running copy was asked for. Sent only where the format has a leader. */
    val leader: Boolean = true,
    val previews: Map<TextChoice, ImageBitmap> = emptyMap(),
    val plainPreview: ImageBitmap? = null,
    val estimate: Long? = null,
    val freeBytes: Long? = null,
    val export: ExportState = ExportState.Idle,
    val confirmCancel: Boolean = false,
    val standing: Standing = Standing(),
    val missing: Set<PartId> = emptySet(),
    /**
     * The [included] parts as the estimate laid them, each fitted to its video as it is now. Null until it has.
     */
    val laid: List<TapePart>? = null,
    val wanted: Wanted = Wanted(),
    /**
     * The quality the running or finished copy was asked for. Null with no copy.
     */
    val madeAt: ExportQuality? = null,
    /** Whether the running or finished copy was asked for with the leader. */
    val madeWithLeader: Boolean = false,
    val offer: PlacementShown? = null,
    val prices: StorePrices? = null,
    /**
     * Whether anything is sold here. Where nothing is (web, desktop, a build with no store key), no paid option is
     * shown.
     */
    val storeOpen: Boolean = true,
    /**
     * The copy that is in the gallery. A copy made after it is another file, and is not.
     */
    val savedOutput: VideoRef? = null,
  ) {
    val finishedOutput: VideoRef?
      get() = (export as? ExportState.Finished)?.output

    val included: List<TapePart>
      get() = tape?.parts?.filter { it.id !in missing }.orEmpty()

    /**
     * The tape's look in the shape picked for this copy.
     */
    val copyLook: VhsLook?
      get() = look?.let { look -> shape?.let { look.copy(shape = it) } ?: look }

    private val contents: ExportContents?
      get() =
        tape?.parts?.takeIf { it.size > 1 }?.let { all ->
          ExportContents(included.size, all.size, (laid ?: included).runtime())
        }

    private val copyOffer: CopyOffer?
      get() =
        offer?.let { shown ->
          CopyOffer(shown.target, shown.target.item?.let { prices?.get(it) }, standing.isMember)
        }

    /**
     * The qualities shown: every offered one where the store is open, the card's among them locked.
     * Where it is closed, only those this standing allows, since the card cannot be had.
     */
    val choosable: List<ExportQuality>
      get() = if (storeOpen) offered else offered.filter(standing::allows).ifEmpty { offered.take(1) }

    val locked: Set<ExportQuality>
      get() = choosable.filterNotTo(mutableSetOf(), standing::allows)

    /**
     * The on-screen text choices shown. Own text is locked for a guest where the store is open, and left out where
     * it is closed, since the card cannot be had.
     */
    val texts: List<TextChoice>
      get() = TextChoice.entries.filter { it != TextChoice.Own || storeOpen || standing.allowsOwnText }

    val lockedTexts: Set<TextChoice>
      get() = if (standing.allowsOwnText) emptySet() else texts.filterTo(mutableSetOf()) { it == TextChoice.Own }

    /**
     * Counts the title's characters that fit the narrowest picture it is drawn on.
     */
    val ownCapacity: Int
      get() = OwnTitle.capacity(OwnTitle.narrowest(laid ?: included, copyLook?.shape?.crop))

    val askAboutWatermark: Boolean
      get() = storeOpen && standing.watermarked

    val promoted: PromoId?
      get() = (offer as? PlacementShown.Promoted)?.promo?.takeIf { step is ExportStep.Done }

    val step: ExportStep
      get() {
        val mine = tape?.id
        val picked = copyLook?.shape ?: PictureShape.Original
        val choices = ExportChoices(picked, quality, text, estimate)
        val picture = previews[text] ?: plainPreview
        // The shape that leaves the picture alone gives the tape's frame, which is its first video's.
        val own = tape?.frame?.aspect ?: WideTube.aspect
        val aspect = picked.crop?.aspect ?: own
        return when {
          export is ExportState.Running && export.tape == mine -> {
            ExportStep.Progress(
              fraction = export.fraction,
              remaining = export.remaining,
              confirmCancel = confirmCancel,
              waiting = export.waiting,
              choices = choices,
              picture = picture,
              aspect = aspect,
            )
          }
          export is ExportState.Finished && export.tape == mine -> {
            val length = copyLength(laid ?: included, madeWithLeader)
            ExportStep.Done(
              output = export.output,
              name = export.name,
              choices = choices.copy(quality = madeAt ?: quality, bytes = export.bytes ?: estimate),
              offer = copyOffer,
              picture = picture,
              aspect = aspect,
              length = length,
              saved = savedOutput == export.output,
              // The estimate is the most a copy could take, so only the size it came out at is held against it.
              storyLimit = StoryLimit.of(length, export.bytes, (madeAt ?: quality).heightPx),
            )
          }
          export is ExportState.Failed && export.tape == mine -> {
            ExportStep.Failed(export.error)
          }
          else -> {
            ExportStep.Options(
              quality = quality,
              shape = picked,
              aspect = aspect,
              own = own,
              output = outputSize(quality, aspect),
              length = copyLength(laid ?: included, leader),
              offered = choosable,
              locked = locked,
              texts = texts,
              lockedTexts = lockedTexts,
              ownText = ownText,
              ownCapacity = ownCapacity,
              askAboutWatermark = askAboutWatermark,
              text = text,
              preview = picture,
              estimateBytes = estimate,
              enoughSpace = if (estimate != null && freeBytes != null) estimate <= freeBytes else null,
              anotherTapeExporting = export is ExportState.Running,
              contents = contents,
              allGone = tape != null && tape.parts.all { it.id in missing },
              leader = leader,
            )
          }
        }
      }
  }

  internal sealed interface Event {
    data object Close : Event

    data class Rename(
      val tape: TapeId,
    ) : Event

    data class Save(
      val output: VideoRef,
      val name: String,
      val destination: SaveDestination,
    ) : Event

    data class Saved(
      val destination: SaveDestination,
      val result: SaveOutcome,
    ) : Event

    data class OpenOffer(
      val target: StoreTarget,
    ) : Event
  }

  private companion object {
    val OwnTextSettle = 300.milliseconds
  }

  @AssistedFactory
  @ManualViewModelAssistedFactoryKey
  @ContributesIntoMap(AppScope::class)
  fun interface Factory : ManualViewModelAssistedFactory {
    fun create(tape: TapeId): ExportModel
  }
}
