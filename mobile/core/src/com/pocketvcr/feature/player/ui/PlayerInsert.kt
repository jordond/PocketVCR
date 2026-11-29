package com.pocketvcr.feature.player.ui

import co.touchlab.kermit.Logger
import com.pocketvcr.core.data.settings.SettingsRepository
import com.pocketvcr.core.data.tape.TapeRepository
import com.pocketvcr.core.domain.crash.reportFailure
import com.pocketvcr.core.domain.deck.Deck
import com.pocketvcr.core.domain.deck.DeckFeedback
import com.pocketvcr.core.domain.deck.InsertTape
import com.pocketvcr.core.domain.look.SeedGenerator
import com.pocketvcr.core.ktx.launchReporting
import com.pocketvcr.core.model.crash.FailureTrigger
import com.pocketvcr.core.model.deck.InsertOutcome
import com.pocketvcr.core.model.deck.InsertStep
import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.platform.app.AppInfo
import com.pocketvcr.core.platform.app.opensTapeOnLogo
import com.pocketvcr.core.platform.crash.CrashReporter
import com.pocketvcr.navigation.PlayerEntry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first

private val Log = Logger.withTag("PlayerInsert")

internal class PlayerInsert(
  private val scope: CoroutineScope,
  private val entry: PlayerEntry,
  private val deck: Deck,
  private val repository: TapeRepository,
  private val settings: SettingsRepository,
  private val seeds: SeedGenerator,
  private val insertTape: InsertTape,
  private val appInfo: AppInfo,
  private val crashReporter: CrashReporter,
  private val analytics: PlayerAnalytics,
  private val feedback: DeckFeedback,
  private val gate: TakeoverGate,
  private val ident: PlayerIdent,
  private val looks: LookSaver,
  private val slides: PictureSlides,
  private val contents: PlayerContents,
  private val state: StateFlow<PlayerModel.State>,
  private val updateState: ((PlayerModel.State) -> PlayerModel.State) -> Unit,
  private val cover: () -> Unit,
  private val fail: (MediaError?) -> Unit,
  private val leaving: () -> Boolean,
  private val leave: () -> Unit,
) {
  var tapeId: TapeId? = null
    private set

  private var loading: Job? = null

  fun insert(id: TapeId) {
    scope.launchReporting(Log, "Could not read the tape to play", onFailure = leave) {
      val tape = repository.tape(id).first()
      if (tape == null) {
        leave()
        return@launchReporting
      }
      tapeId = id
      looks.tape = id
      val look = tape.look ?: settings.settings.value.defaultLook(seed = seeds.next())
      if (tape.look == null) looks.save(id, look)
      updateState { it.copy(look = look, tape = it.tape.inserted(tape)) }
      slides.follow(tape.parts)
      load(tape)
      follow(id)
    }
  }

  fun cancel() {
    loading?.cancel()
  }

  /**
   * Follows the tape on the shelf once it is in. The look is the Model's from here on, so a later
   * emission only renames the tape. A read that fails stops following and leaves the tape playing.
   */
  private fun follow(id: TapeId) {
    scope.launchReporting(Log, "Could not follow the tape on the shelf") {
      repository.tape(id).collect { current ->
        if (current != null) {
          updateState { it.copy(tape = it.tape.following(current)) }
          slides.follow(current.parts)
          contents.follow(current)
        }
      }
    }
  }

  /**
   * Hands the deck the videos of [from], or of the tape as the shelf has it now, that play. A copy the
   * system interrupted ends the load quietly, without a dialog: the videos that were added are kept,
   * and the player's own Cancel never reaches here, because it cancels the load itself.
   */
  fun load(from: Tape? = null) {
    if (leaving()) return
    feedback.resume()
    loading =
      scope.launchReporting(Log, "Could not load the tape", onFailure = ::failLoad) {
        val id = tapeId ?: return@launchReporting
        val tape = from ?: repository.tape(id).first()
        if (tape == null) {
          leave()
          return@launchReporting
        }
        val startAt = (entry as? PlayerEntry.AtPart)?.part
        // The logo is the head of the tape, so a tape put back at a later video opens without it.
        val head = appInfo.opensTapeOnLogo && startAt == null && settings.settings.value.autoPlay
        val result =
          insertTape(tape, deck, startAt, look = { state.value.look }, holdPlay = head) { onInsertStep(tape, it) }
        when (result) {
          InsertOutcome.Inserted -> {
            gate.handOff()
            cover()
            if (head) ident.begin()
          }
          is InsertOutcome.Failed -> {
            gate.handOff()
            analytics.playbackFailed(result.error)
            crashReporter.reportFailure(result.error, FailureTrigger.Playback)
            fail(result.error)
          }
          InsertOutcome.Interrupted -> {
            leave()
          }
        }
      }
  }

  private fun onInsertStep(
    tape: Tape,
    step: InsertStep,
  ) {
    when (step) {
      is InsertStep.Waiting -> {
        updateState { it.copy(load = it.load.copy(wait = step.wait?.toPlayerWait())) }
      }
      is InsertStep.Resolved -> {
        updateState { it.copy(tape = it.tape.copy(playing = step.playback.parts.map { played -> played.part.id })) }
        contents.loaded(tape, step.playback)
      }
      is InsertStep.Framed -> {
        updateState { it.copy(tape = it.tape.copy(pictureAspect = step.frame.aspect)) }
      }
    }
  }

  private fun failLoad() {
    gate.handOff()
    fail(null)
  }
}
