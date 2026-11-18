package com.pocketvcr.feature.trim.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.platform.display.PaleSystemBarIconsEffect
import com.pocketvcr.core.platform.media.PictureScale
import com.pocketvcr.core.platform.media.TapePicture
import com.pocketvcr.feature.trim.ui.components.KeepQuestion
import com.pocketvcr.feature.trim.ui.components.TrimBanner
import com.pocketvcr.feature.trim.ui.components.TrimBar
import com.pocketvcr.feature.trim.ui.components.TrimButtons
import com.pocketvcr.feature.trim.ui.components.TrimHeader
import com.pocketvcr.feature.trim.ui.components.TrimJoinLine
import com.pocketvcr.feature.trim.ui.components.TrimKeys
import com.pocketvcr.feature.trim.ui.components.TrimReadouts
import com.pocketvcr.feature.trim.ui.components.TrimScaleLine
import com.pocketvcr.feature.trim.ui.components.TrimStatusLine
import com.pocketvcr.ui.components.Television
import com.pocketvcr.ui.kit.Ground
import com.pocketvcr.ui.kit.safePadding
import com.pocketvcr.ui.kit.scrollFade
import com.pocketvcr.ui.kit.scrollUnderBars
import com.pocketvcr.ui.locals.LocalAppNavigator
import com.pocketvcr.ui.navigation.TrimOrigin
import com.pocketvcr.ui.theme.Ground
import com.pocketvcr.ui.theme.Theme
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberDispatcher
import dev.stateholder.extensions.HandleEvents
import dev.stateholder.extensions.collectAsState
import dev.zacsweers.metrox.viewmodel.metroViewModel
import kotlin.time.Duration

@Composable
internal fun TrimScreen(
  tape: TapeId,
  part: PartId,
  at: Duration?,
  origin: TrimOrigin,
  model: TrimModel = metroViewModel(),
) {
  val navigator = LocalAppNavigator.current
  val state by model.collectAsState()

  LaunchedEffect(model, tape, part) { model.open(tape, part, at, origin) }
  HandleEvents(model) { event ->
    when (event) {
      TrimModel.Event.Leave -> {
        if (origin == TrimOrigin.Player) navigator.returnToPlayer(tape, part) else navigator.leaveTrim()
      }
    }
  }
  LifecycleEventEffect(Lifecycle.Event.ON_STOP) { model.background() }
  NavigationBackHandler(
    state = rememberNavigationEventState(NavigationEventInfo.None),
    onBackCompleted = model::back,
  )
  PaleSystemBarIconsEffect()

  val dispatcher =
    rememberDispatcher<TrimAction> { action ->
      when (action) {
        TrimAction.Back -> model.back()
        TrimAction.Keep -> model.keep()
        TrimAction.Discard -> model.leave()
        TrimAction.CarryOn -> model.carryOn()
        TrimAction.WholeVideo -> model.wholeVideo()
        TrimAction.StampStart -> model.stamp(Tab.Start)
        TrimAction.StampEnd -> model.stamp(Tab.End)
        TrimAction.Preview -> model.preview()
        TrimAction.PlayPause -> model.playPause()
        is TrimAction.Outer -> model.outer(action.way)
        is TrimAction.Search -> model.search(action.way, action.held)
        TrimAction.ToggleZoom -> model.toggleZoom()
        is TrimAction.SeekTo -> model.moveTo(action.at)
        TrimAction.BeginScrub -> model.beginScrub()
        is TrimAction.ScrubTo -> model.moveTo(action.at)
        is TrimAction.MoveTab -> model.moveTab(action.tab, action.at, action.stop)
        is TrimAction.NudgeTab -> model.nudge(action.tab, action.way)
        TrimAction.EndScrub -> model.endScrub()
      }
    }

  TrimScreen(
    state = state,
    picture = { modifier -> TapePicture(model.player, state.pictureAspect, modifier, PictureScale.Fit) },
    dispatcher = dispatcher,
  )
}

/** The trim screen: the clean picture, the gauge, the display, the keys, and the two buttons. */
@Composable
internal fun TrimScreen(
  state: TrimModel.State,
  picture: @Composable (Modifier) -> Unit,
  dispatcher: Dispatcher<TrimAction>,
  modifier: Modifier = Modifier,
) {
  val largeText = LocalDensity.current.fontScale >= Trim.LargeTextScale
  val currentState by rememberUpdatedState(state)
  val currentPicture by rememberUpdatedState(picture)
  // One node that moves between the layouts, so turning the phone does not rebuild the platform surface under it.
  val television =
    remember {
      movableContentOf<Modifier> { modifier ->
        Television(modifier, on = currentState.ready) { currentPicture(Modifier.fillMaxSize()) }
      }
    }

  Ground(Ground.Night, modifier.fillMaxSize()) {
    BoxWithConstraints(Modifier.fillMaxSize().safePadding(WindowInsetsSides.Horizontal)) {
      val landscape = maxWidth > maxHeight
      when {
        landscape && maxHeight >= Theme.sizes.trimLandscapeHeight -> WideLayout(state, television, dispatcher)
        landscape -> LandscapeLayout(state, television, dispatcher, largeText)
        else -> PhoneLayout(state, television, dispatcher, largeText)
      }
    }
    KeepQuestion(state.asking, dispatcher)
  }
}

@Composable
private fun PhoneLayout(
  state: TrimModel.State,
  television: @Composable (Modifier) -> Unit,
  dispatcher: Dispatcher<TrimAction>,
  largeText: Boolean,
) {
  Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    Column(
      Modifier
        .fillMaxHeight()
        .widthIn(max = Theme.sizes.trimPane)
        .fillMaxWidth()
        .padding(horizontal = Theme.spacing.screenSide)
        .safePadding(WindowInsetsSides.Bottom)
        .padding(bottom = Theme.spacing.md),
      verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      val scroll = rememberScrollState()
      Column(
        Modifier
          .weight(1f, fill = false)
          .scrollFade(scroll)
          .scrollUnderBars(scroll, WindowInsetsSides.Top)
          .padding(top = Theme.spacing.sm),
        verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        TrimHeader(state, dispatcher)
        television(Modifier.width(if (largeText) Theme.sizes.trimTelevisionLarge else Theme.sizes.trimTelevision))
        TrimControls(state, dispatcher, largeText, notes = true, oneRow = false)
      }
      TrimButtons(state, stacked = largeText, dispatcher = dispatcher)
    }
  }
}

@Composable
private fun LandscapeLayout(
  state: TrimModel.State,
  television: @Composable (Modifier) -> Unit,
  dispatcher: Dispatcher<TrimAction>,
  largeText: Boolean,
) {
  Row(
    Modifier.fillMaxSize().padding(horizontal = Theme.spacing.screenSide),
    horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xl),
  ) {
    Column(
      Modifier.width(Theme.sizes.trimLandscapePicture).fillMaxHeight().safePadding(WindowInsetsSides.Vertical),
      verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
    ) {
      TrimHeader(state, dispatcher)
      television(Modifier.width(Theme.sizes.trimLandscapePicture))
    }
    PinnedButtons(state, dispatcher, largeText, Modifier.weight(1f)) {
      TrimControls(state, dispatcher, largeText, notes = false, oneRow = true)
    }
  }
}

@Composable
private fun WideLayout(
  state: TrimModel.State,
  television: @Composable (Modifier) -> Unit,
  dispatcher: Dispatcher<TrimAction>,
) {
  Row(
    Modifier.fillMaxSize().padding(horizontal = Theme.spacing.xxl),
    horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xl),
  ) {
    Column(
      Modifier
        .weight(1f)
        .fillMaxHeight()
        .safePadding(WindowInsetsSides.Vertical)
        .padding(top = Theme.spacing.xl),
      verticalArrangement = Arrangement.spacedBy(Theme.spacing.md),
    ) {
      TrimHeader(state, dispatcher)
      Column(Modifier.weight(1f).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        television(Modifier.widthIn(max = Theme.sizes.trimTelevisionWide).fillMaxWidth())
      }
    }
    PinnedButtons(
      state,
      dispatcher,
      largeText = false,
      Modifier.width(Theme.sizes.trimPane),
      controlsPadding = PaddingValues(top = Theme.spacing.xl),
    ) {
      TrimControls(state, dispatcher, largeText = false, notes = true, oneRow = false)
    }
  }
}

/**
 * The two buttons stay on screen under [controls], which scroll and fade at the edge when they do
 * not fit: on a short phone the buttons would otherwise sit below the bottom with nothing to say so.
 */
@Composable
private fun PinnedButtons(
  state: TrimModel.State,
  dispatcher: Dispatcher<TrimAction>,
  largeText: Boolean,
  modifier: Modifier = Modifier,
  controlsPadding: PaddingValues = PaddingValues(),
  controls: @Composable () -> Unit,
) {
  Column(
    modifier.fillMaxHeight().safePadding(WindowInsetsSides.Bottom).padding(bottom = Theme.spacing.sm),
    verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
  ) {
    val scroll = rememberScrollState()
    Column(
      Modifier
        .weight(1f, fill = false)
        .scrollFade(scroll)
        .scrollUnderBars(scroll, WindowInsetsSides.Top)
        .padding(controlsPadding),
    ) { controls() }
    TrimButtons(state, stacked = largeText, dispatcher = dispatcher)
  }
}

/**
 * Everything under the picture, top to bottom: what is wrong or waited for, what the bar shows, the
 * bar, the display, the status line, the keys and the join line. The two buttons sit outside it. A phone on its
 * side has no room for the two lines, so [notes] drops them.
 */
@Composable
private fun TrimControls(
  state: TrimModel.State,
  dispatcher: Dispatcher<TrimAction>,
  largeText: Boolean,
  notes: Boolean,
  oneRow: Boolean,
  modifier: Modifier = Modifier,
) {
  Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs)) {
    TrimBanner(state)
    TrimScaleLine(state, dispatcher)
    TrimBar(
      draft = state.draft,
      place = state.place,
      zoomed = state.zoomed,
      windowStart = state.windowStart,
      frames = state.frames,
      enabled = state.ready,
      dispatcher = dispatcher,
    )
    TrimReadouts(
      place = state.place,
      start = state.draft.from,
      end = state.draft.at(Tab.End),
      length = state.draft.part,
      tapeTime = state.tapeTime,
      largeText = largeText,
    )
    if (notes && state.ready) TrimStatusLine(state.status)
    TrimKeys(
      playing = state.playing,
      previewing = state.previewing,
      enabled = state.ready,
      oneRow = oneRow,
      dispatcher = dispatcher,
    )
    if (notes && state.joined && state.phase !is Phase.TooShort) TrimJoinLine()
  }
}
