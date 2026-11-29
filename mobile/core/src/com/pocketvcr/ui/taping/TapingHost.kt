package com.pocketvcr.ui.taping

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.pocketvcr.designsystem.motion.LocalMotionClock
import com.pocketvcr.designsystem.motion.LocalReducedMotion
import com.pocketvcr.designsystem.motion.MotionClock
import com.pocketvcr.designsystem.motion.progressSince
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.taping_ready
import com.pocketvcr.resources.taping_tag_new
import com.pocketvcr.resources.taping_tag_onto
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

private val LandingWait = 1500.milliseconds

// A dropped run plays backwards this many times faster than it played.
private const val RewindSpeed = 2

private class Rewind(
  val from: Duration,
  val startMillis: Long,
) {
  val length: Duration = from / RewindSpeed

  fun moment(clock: MotionClock): TapingMoment = tapingMoment(from * (1.0 - clock.progressSince(startMillis, length)))
}

/**
 * Times the [session]'s run on the motion clock, so the stage and its progress cannot disagree. The session decides
 * whether the run moves on or waits when a stage has run its length. The back gesture skips a tape that has been made
 * and does nothing before that.
 */
@Composable
internal fun TapingHost(
  session: TapingSession,
  modifier: Modifier = Modifier,
) {
  val run = session.run ?: return
  val clock = LocalMotionClock.current
  val stageStart = remember(clock, run.stage) { Snapshot.withoutReadObservation { clock.nowMillis } }
  val rewind =
    remember(clock, run.rewinding) {
      if (run.rewinding) {
        Snapshot.withoutReadObservation {
          val played = run.stage.length * clock.progressSince(stageStart, run.stage.length).toDouble()
          Rewind(from = run.stage.start + played, startMillis = clock.nowMillis)
        }
      } else {
        null
      }
    }
  val stage by remember(clock, rewind, run.stage) {
    derivedStateOf { rewind?.moment(clock)?.stage ?: run.stage }
  }

  NavigationBackHandler(
    state = rememberNavigationEventState(NavigationEventInfo.None),
    onBackCompleted = session::skip,
  )

  if (rewind != null) {
    LaunchedEffect(clock, rewind) {
      clock.animateSequence(rewind.startMillis, rewind.length)
      session.clear()
    }
  } else {
    LaunchedEffect(clock, stageStart, run.stage) {
      clock.animateSequence(stageStart, run.stage.length)
      session.stageEnded(run.stage)
    }
  }
  if (run.stage == TapingStage.Sleeving && run.ended && run.landing == null) {
    LaunchedEffect(clock) {
      clock.animateSequence(Snapshot.withoutReadObservation { clock.nowMillis }, LandingWait)
      session.goUnplaced()
    }
  }

  val several = run.several
  val flightIndex = several?.count?.position?.minus(1)
  val flightCell = several?.let { it.cells.flightAt(it.count.position - 1) }
  val flightStart = remember(clock, flightIndex) { Snapshot.withoutReadObservation { clock.nowMillis } }
  if (flightCell != null) {
    LaunchedEffect(clock, flightStart) { clock.animateSequence(flightStart, TapingFlightLength) }
  }
  val readyLine =
    several?.let { stringResource(Res.string.taping_ready, it.count.onTape, it.count.tapeTotal) }
  val tag =
    several?.let {
      when {
        it.onto != null -> stringResource(Res.string.taping_tag_onto, it.onto)
        it.videos > 1 -> stringResource(Res.string.taping_tag_new, it.videos)
        else -> null
      }
    }

  TapeTaping(
    stage = stage,
    progress = { rewind?.moment(clock)?.progress ?: clock.progressSince(stageStart, run.stage.length) },
    print = if (readyLine != null) run.print.copy(secondLine = readyLine) else run.print,
    cell = run.cell,
    landing = { session.run?.landing },
    reducedMotion = LocalReducedMotion.current,
    onSkip = session::skip,
    modifier = modifier,
    tag = tag,
    headline = run.headline,
    flight =
      flightCell?.let { cell -> { TapingFlight(cell, clock.progressSince(flightStart, TapingFlightLength)) } },
    card =
      if (several != null && rewind == null) {
        {
          TapingProgressCard(
            count = several.count,
            onCancel = several.actions.cancel,
            onKeepBrowsing = several.actions.keepBrowsing,
            modifier =
              Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
                .padding(Theme.spacing.md),
          )
        }
      } else {
        null
      },
  )
}
