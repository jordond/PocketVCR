package com.pocketvcr.feature.counter.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.dp
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.platform.picker.rememberVideoPicker
import com.pocketvcr.designsystem.kit.button.Button
import com.pocketvcr.designsystem.kit.button.ButtonSize
import com.pocketvcr.designsystem.kit.foundation.GroundSurface
import com.pocketvcr.designsystem.kit.overlay.snackbar.SnackbarHostState
import com.pocketvcr.designsystem.kit.overlay.snackbar.SnackbarMessage
import com.pocketvcr.designsystem.kit.overlay.snackbar.SnackbarProvider
import com.pocketvcr.designsystem.kit.text.Tag
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.motion.LocalReducedMotion
import com.pocketvcr.designsystem.motion.rememberLoopPhase
import com.pocketvcr.designsystem.motion.skipMotion
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.preview.WindowPreviews
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Motion
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.navigation.AppNavigator
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.counter_body
import com.pocketvcr.resources.counter_no_tape
import com.pocketvcr.resources.counter_pick
import com.pocketvcr.resources.counter_tag
import com.pocketvcr.resources.counter_taping_headline
import com.pocketvcr.resources.counter_title
import com.pocketvcr.resources.deck_readout_empty
import com.pocketvcr.resources.osd_speed_sp
import com.pocketvcr.resources.osd_stop
import com.pocketvcr.resources.shelf_unreadable
import com.pocketvcr.ui.hardware.deck.DeckKeys
import com.pocketvcr.ui.hardware.deck.VcrDeck
import com.pocketvcr.ui.hardware.television.BlueScreen
import com.pocketvcr.ui.hardware.television.OsdOverlay
import com.pocketvcr.ui.hardware.television.Television
import com.pocketvcr.ui.locals.LocalPlayerOrigin
import com.pocketvcr.ui.locals.LocalTapingSession
import com.pocketvcr.ui.sleeve.OriginKind
import com.pocketvcr.ui.sleeve.SleeveOrigin
import com.pocketvcr.ui.sleeve.rememberSleeveMeasures
import com.pocketvcr.ui.sleeve.tapePrint
import com.pocketvcr.ui.taping.TapingSession
import com.pocketvcr.ui.web.LocalAppReady
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberDispatcher
import dev.stateholder.dispatcher.rememberRelay
import dev.stateholder.extensions.HandleEvents
import dev.stateholder.extensions.collectAsState
import dev.zacsweers.metrox.viewmodel.metroViewModel
import kotlinx.datetime.TimeZone
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource

// Fits the text and the deck beside the television, as an expanded window's pane does.
private val TwoPaneMin = 840.dp

private const val SleeveShare = 0.6f

private const val BlinkLit = 0.5f

@Composable
internal fun CounterScreen(
  navigator: AppNavigator,
  model: CounterModel = metroViewModel(),
) {
  val state by model.collectAsState()
  val taping = LocalTapingSession.current
  val playerOrigin = LocalPlayerOrigin.current
  val picker = rememberVideoPicker(model::picked)
  val snackbars = remember { SnackbarHostState() }
  val zone = remember { TimeZone.currentSystemDefault() }
  var made by remember { mutableStateOf<CounterModel.Event.Made?>(null) }
  var television by remember { mutableStateOf<Rect?>(null) }
  val measures = rememberSleeveMeasures()

  HandleEvents(model) { event ->
    when (event) {
      is CounterModel.Event.Made -> made = event
      is CounterModel.Event.Play -> navigator.toPlayer(event.tape)
      CounterModel.Event.Unreadable -> snackbars.show(SnackbarMessage(text = getString(Res.string.shelf_unreadable)))
    }
  }

  val pending = made
  val print = pending?.let { tapePrint(it.tape, zone, it.picture) }
  LaunchedEffect(pending?.tape?.id) {
    if (pending == null || print == null) return@LaunchedEffect
    taping.begin(print, cell = null, tape = pending.tape.id, headline = Res.string.counter_taping_headline)
  }
  val landing =
    remember(television, print, measures) {
      val screen = television ?: return@remember null
      val printed = print ?: return@remember null
      val room = Size(screen.width * SleeveShare, screen.height * SleeveShare)
      SleeveOrigin
        .fitted(Rect(screen.center - Offset(room.width, room.height) / 2f, room), measures, printed)
        .copy(kind = OriginKind.Sleeve)
    }
  LaunchedEffect(pending?.tape?.id, landing) {
    if (pending != null && landing != null) taping.land(pending.tape.id, landing)
  }
  val reducedMotion = LocalReducedMotion.current
  PlayWhenLanded(taping, reducedMotion) { tape ->
    made = null
    playerOrigin.give(tape, landing?.takeIf { pending?.tape?.id == tape })
    navigator.toPlayer(tape)
  }

  // The page's loading screen goes once the counter has drawn.
  val ready = LocalAppReady.current
  LaunchedEffect(ready) { ready() }

  val dispatcher =
    rememberDispatcher<CounterAction> { action ->
      when (action) {
        CounterAction.Pick -> picker.pick(1)
        is CounterAction.PlaceTelevision -> television = action.bounds
      }
    }

  SnackbarProvider(modifier = Modifier.fillMaxSize(), state = snackbars) {
    CounterScreen(adding = state.adding || pending != null, dispatcher = dispatcher)
  }
}

/**
 * Calls [play] once with the tape of a run that has landed its sleeve, or that ends with a tape made
 * when it was skipped. The overlay stops drawing the sleeve as it lands, which is when the takeover
 * starts drawing it. A run that rewinds, for an unreadable video, plays nothing.
 */
@Composable
private fun PlayWhenLanded(
  taping: TapingSession,
  reducedMotion: Boolean,
  play: (TapeId) -> Unit,
) {
  val onPlay by rememberUpdatedState(play)
  LaunchedEffect(taping, reducedMotion) {
    var made: TapeId? = null
    var played: TapeId? = null
    snapshotFlow { taping.run }.collect { run ->
      val tape = run?.tape
      when {
        run == null -> {
          made?.takeIf { it != played }?.let(onPlay)
        }
        run.rewinding -> {
          made = null
        }
        tape != null && tape != played && run.stage.onShelf(reducedMotion) -> {
          played = tape
          onPlay(tape)
        }
        else -> {
          made = tape
        }
      }
      if (run == null) made = null
    }
  }
}

@Composable
internal fun CounterScreen(
  adding: Boolean,
  dispatcher: Dispatcher<CounterAction>,
  modifier: Modifier = Modifier,
) {
  val onPick = dispatcher.rememberRelay(CounterAction.Pick)
  val onTelevision = { bounds: Rect -> dispatcher(CounterAction.PlaceTelevision(bounds)) }
  GroundSurface(Ground.Night, modifier.fillMaxSize()) {
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
      if (maxWidth >= TwoPaneMin) {
        // Laid out as the expanded player is, so the counter and the player it opens share their places.
        Row(
          modifier = Modifier.fillMaxSize().padding(horizontal = Theme.spacing.screenSide),
          horizontalArrangement = Arrangement.spacedBy(Theme.sizes.paneSpacer),
        ) {
          Box(
            modifier =
              Modifier
                .weight(1f)
                .fillMaxHeight()
                .padding(end = Theme.elevation.lg, top = Theme.spacing.xl, bottom = Theme.spacing.xl),
            contentAlignment = Alignment.Center,
          ) {
            NoTapeTelevision(Modifier.onGloballyPositioned { onTelevision(it.boundsInRoot()) })
          }
          // The pane scrolls where a short window cannot hold it all, so the button is never squeezed.
          CounterPane(
            adding,
            onPick,
            Modifier
              .width(Theme.sizes.paneWidth)
              .fillMaxHeight()
              .verticalScroll(rememberScrollState())
              .padding(vertical = Theme.spacing.xl),
          )
        }
      } else {
        // A desktop window narrowed after loading keeps the counter in one column.
        Column(
          modifier =
            Modifier
              .fillMaxSize()
              .verticalScroll(rememberScrollState())
              .padding(horizontal = Theme.spacing.xl, vertical = Theme.spacing.md),
          verticalArrangement = Arrangement.spacedBy(Theme.spacing.lg),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          NoTapeTelevision(
            Modifier
              .widthIn(max = Theme.sizes.paneWidth)
              .fillMaxWidth()
              .onGloballyPositioned { onTelevision(it.boundsInRoot()) },
          )
          CounterPane(adding, onPick, Modifier.widthIn(max = Theme.sizes.paneWidth).fillMaxWidth())
        }
      }
    }
  }
}

@Composable
private fun NoTapeTelevision(modifier: Modifier = Modifier) {
  val still = skipMotion()
  val blink = rememberLoopPhase(Motion.BlinkLoop, label = "CounterNoTape", frozenPhase = if (still) 0f else null)
  val lit by remember(blink) { derivedStateOf { blink.value < BlinkLit } }
  val noTape = stringResource(Res.string.counter_no_tape)
  Television(modifier, playing = false) {
    BlueScreen(Modifier.matchParentSize())
    OsdOverlay(
      modifier = Modifier.matchParentSize(),
      topLeft = stringResource(Res.string.osd_stop),
      topRight = stringResource(Res.string.osd_speed_sp),
      bottomLeft = "0:00:00",
      centre = noTape.takeIf { lit },
    )
  }
}

@Composable
private fun CounterPane(
  adding: Boolean,
  onPick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val keys = remember { DeckKeys(onCommand = {}, onEject = {}, enabled = false) }
  Column(
    modifier = modifier,
    verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm, Alignment.CenterVertically),
  ) {
    Tag(stringResource(Res.string.counter_tag), tiltDegrees = -2f)
    Text(Res.string.counter_title, color = Theme.colors.content, style = Theme.typography.screenTitle)
    Text(Res.string.counter_body, color = Theme.colors.contentMuted, style = Theme.typography.bodyLarge)
    Box(Modifier.padding(bottom = Theme.spacing.sm).padding(end = Theme.elevation.lg)) {
      VcrDeck(
        readout = stringResource(Res.string.deck_readout_empty),
        status = stringResource(Res.string.counter_no_tape),
        tape = null,
        lid = { 0f },
        elevation = Theme.elevation.lg,
        keys = keys,
        clockUnset = true,
        modifier = Modifier.fillMaxWidth(),
      )
    }
    Button(
      text = Res.string.counter_pick,
      onClick = onPick,
      modifier = Modifier.fillMaxWidth(),
      size = ButtonSize.Large,
      loading = adding,
      enabled = !adding,
    )
  }
}

private class CounterProvider : PreviewParameterProvider<Boolean> {
  override val values = sequenceOf(false, true)
}

@WindowPreviews
@Composable
private fun CounterScreenPreview(
  @PreviewParameter(CounterProvider::class) adding: Boolean,
) {
  PreviewTheme(Ground.Night) { CounterScreen(adding = adding, dispatcher = {}) }
}

@LargeTextPreview
@Composable
private fun CounterScreenLargeTextPreview() {
  PreviewTheme(Ground.Night) { CounterScreen(adding = false, dispatcher = {}) }
}
