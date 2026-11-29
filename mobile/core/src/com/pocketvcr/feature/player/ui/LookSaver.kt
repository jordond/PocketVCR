package com.pocketvcr.feature.player.ui

import co.touchlab.kermit.Logger
import com.pocketvcr.core.data.tape.TapeRepository
import com.pocketvcr.core.ktx.launchReporting
import com.pocketvcr.core.model.look.VhsLook
import com.pocketvcr.core.model.tape.TapeId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

internal val SaveDelay = 500.milliseconds

private val Log = Logger.withTag("LookSaver")

/**
 * Saves the tape's look. Saves run one after another in the application scope so that they finish
 * even when the screen has gone, and a look being dragged is saved once it has rested.
 */
internal class LookSaver(
  private val scope: CoroutineScope,
  private val appScope: CoroutineScope,
  private val repository: TapeRepository,
) {
  var tape: TapeId? = null
  private var unsaved: VhsLook? = null
  private var timer: Job? = null
  private var saving: Job? = null

  fun save(
    id: TapeId,
    look: VhsLook,
  ) {
    val before = saving
    saving =
      appScope.launchReporting(Log, "Could not keep the tape's look") {
        before?.join()
        repository.setLook(id, look)
      }
  }

  fun change(look: VhsLook) {
    if (tape == null) return
    unsaved = look
    timer?.cancel()
    timer =
      scope.launch {
        delay(SaveDelay)
        flush()
      }
  }

  fun flush() {
    timer?.cancel()
    val look = unsaved ?: return
    unsaved = null
    tape?.let { save(it, look) }
  }

  suspend fun settle() {
    saving?.join()
  }
}
