package com.pocketvcr.feature.intro.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.Dp
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.pocketvcr.designsystem.kit.button.Button
import com.pocketvcr.designsystem.kit.button.ButtonSize
import com.pocketvcr.designsystem.kit.button.ButtonVariant
import com.pocketvcr.designsystem.kit.foundation.GroundSurface
import com.pocketvcr.designsystem.kit.input.Switch
import com.pocketvcr.designsystem.kit.text.ScreenTitle
import com.pocketvcr.designsystem.kit.text.Tag
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.motion.LocalMotionFrozen
import com.pocketvcr.designsystem.motion.skipMotion
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.preview.WindowPreviews
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Motion
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.designsystem.window.LocalWindowClass
import com.pocketvcr.feature.intro.ui.components.IntroCardBody
import com.pocketvcr.feature.intro.ui.components.IntroLook
import com.pocketvcr.feature.intro.ui.components.IntroStage
import com.pocketvcr.feature.intro.ui.components.IntroTicker
import com.pocketvcr.feature.intro.ui.components.LocalIntroPlaying
import com.pocketvcr.feature.intro.ui.components.PageDots
import com.pocketvcr.feature.intro.ui.components.look
import com.pocketvcr.feature.intro.ui.components.rememberArrival
import com.pocketvcr.navigation.AppNavigator
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.intro_skip
import com.pocketvcr.resources.intro_step
import com.pocketvcr.resources.intro_step_description
import com.pocketvcr.resources.intro_usage_counts
import com.pocketvcr.resources.settings_usage_counts
import com.pocketvcr.ui.brand.RewindSplash
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberDispatcher
import dev.stateholder.dispatcher.rememberRelay
import dev.stateholder.extensions.HandleEvents
import dev.stateholder.extensions.collectAsState
import dev.zacsweers.metrox.viewmodel.metroViewModel
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

private const val RiseStagger = 100

@Composable
internal fun IntroScreen(
  splash: Boolean,
  navigator: AppNavigator,
  model: IntroModel = metroViewModel(),
) {
  val pagerState = rememberPagerState { IntroCard.entries.size }
  val scope = rememberCoroutineScope()
  val still = rememberUpdatedState(skipMotion())
  var splashShowing by rememberSaveable { mutableStateOf(splash && !still.value) }
  val showSplash = splashShowing && !still.value
  var skips by remember { mutableIntStateOf(0) }

  val state by model.collectAsState()

  HandleEvents(model) { event ->
    when (event) {
      IntroModel.Event.Leave -> navigator.leaveIntro()
    }
  }

  fun scrollTo(page: Int) {
    scope.launch { if (still.value) pagerState.scrollToPage(page) else pagerState.animateScrollToPage(page) }
  }
  val dispatcher =
    rememberDispatcher<IntroAction> { action ->
      when (action) {
        IntroAction.Next -> scrollTo(IntroPaging.next(pagerState.currentPage))
        IntroAction.Back -> scrollTo(IntroPaging.previous(pagerState.currentPage))
        IntroAction.Skip -> model.skip(pagerState.currentPage)
        IntroAction.Finish -> model.finish(pagerState.currentPage)
        is IntroAction.SetUsageCounts -> model.setUsageCounts(action.on)
      }
    }

  // The usage counts notice counts as shown once the last card has settled in front. A skip from an
  // earlier card leaves it for the shelf to say.
  val onLastCard = !showSplash && pagerState.settledPage == IntroCard.entries.lastIndex
  LaunchedEffect(onLastCard) { if (onLastCard) model.noticeSeen() }

  // Back during the splash skips to its hand-off, as a tap does, and never leaves the intro.
  NavigationBackHandler(
    state = rememberNavigationEventState(NavigationEventInfo.None),
    isBackEnabled = showSplash,
    onBackCompleted = { skips++ },
  )
  NavigationBackHandler(
    state = rememberNavigationEventState(NavigationEventInfo.None),
    isBackEnabled = !showSplash && pagerState.currentPage > 0,
    onBackCompleted = dispatcher.rememberRelay(IntroAction.Back),
  )

  Box(Modifier.fillMaxSize()) {
    IntroScreen(pagerState = pagerState, dispatcher = dispatcher, live = !showSplash, usageCounts = state.usageCounts)
    if (showSplash) {
      RewindSplash(skips = skips, onSkip = { skips++ }, onHandedOff = { splashShowing = false })
    }
  }
}

/**
 * Shows the cards. With [live] false, as under the splash, they are hidden from accessibility and the
 * keyboard, and card 1 holds its words and loops until the splash hands off. [usageCounts] is the switch
 * on the last card, or null where nothing is counted, which leaves the notice out.
 */
@Composable
internal fun IntroScreen(
  pagerState: PagerState,
  dispatcher: Dispatcher<IntroAction>,
  modifier: Modifier = Modifier,
  live: Boolean = true,
  usageCounts: Boolean? = null,
) {
  // Under the splash the cards are hidden from accessibility and the keyboard, as the deck is under the
  // remote, so nothing beneath it can be read, focused or pressed.
  HorizontalPager(
    state = pagerState,
    modifier =
      modifier
        .fillMaxSize()
        .focusProperties { canFocus = live }
        .then(if (live) Modifier else Modifier.clearAndSetSemantics {}),
  ) { page ->
    CompositionLocalProvider(LocalIntroPlaying provides (pagerState.settledPage == page && live)) {
      IntroPage(
        card = IntroCard.entries[page],
        page = page,
        active = pagerState.currentPage == page && live,
        usageCounts = usageCounts.takeUnless { IntroCard.entries[page].canSkip },
        dispatcher = dispatcher,
      )
    }
  }
}

@Composable
private fun IntroPage(
  card: IntroCard,
  page: Int,
  active: Boolean,
  usageCounts: Boolean?,
  dispatcher: Dispatcher<IntroAction>,
) {
  IntroGroundBox(card.ground, Modifier.fillMaxSize().clipToBounds()) {
    val look = card.look()
    val window = LocalWindowClass.current
    val side = Modifier.padding(horizontal = Theme.spacing.screenSide)
    val skip: @Composable () -> Unit = { SkipRow(card, look, dispatcher) }
    val words: @Composable (Modifier) -> Unit = { IntroWords(card, page, look, active, it) }
    val dots: @Composable () -> Unit = {
      if (usageCounts != null) UsageCountsNotice(usageCounts, look, dispatcher, side)
      PageDots(count = IntroCard.entries.size, selected = page, color = look.text)
    }
    val button: @Composable () -> Unit = {
      Button(
        text = card.button,
        onClick = dispatcher.rememberRelay(if (card.canSkip) IntroAction.Next else IntroAction.Finish),
        // No button spans a large window.
        modifier = (if (window.large) Modifier.width(Theme.sizes.buttonMaxWidth) else Modifier).fillMaxWidth(),
        variant = look.button,
        size = ButtonSize.Large,
      )
    }

    BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding().padding(vertical = Theme.spacing.md)) {
      // Halves for a two-pane window and a phone on its side. A large one-pane window keeps the card
      // upright whatever its shape.
      if (window.twoPane || (!window.large && maxWidth > maxHeight)) {
        Row(
          modifier = side.fillMaxSize(),
          horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xl),
        ) {
          IntroStage(card, look, active, Modifier.weight(1f).fillMaxHeight())
          Column(
            modifier = Modifier.weight(1f).fillMaxHeight(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Theme.spacing.md),
          ) {
            skip()
            Column(
              modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
              verticalArrangement = Arrangement.Center,
            ) {
              words(Modifier)
            }
            dots()
            button()
          }
        }
      } else {
        Column(
          modifier = Modifier.fillMaxSize(),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(Theme.spacing.md),
        ) {
          Box(side) { skip() }
          IntroCardBody(
            illustration = { IntroStage(card, look, active, side.fillMaxSize()) },
            band = {
              IntroTicker(stringResource(card.ticker), band = look.tickerBand, color = look.tickerText)
            },
            words = { words(if (window.large) side.widthIn(max = Theme.sizes.snackbarMaxWidth) else side) },
            modifier = Modifier.weight(1f),
          )
          dots()
          Box(side) { button() }
        }
      }
    }
  }
}

@Composable
private fun UsageCountsNotice(
  on: Boolean,
  look: IntroLook,
  dispatcher: Dispatcher<IntroAction>,
  modifier: Modifier = Modifier,
) {
  val label = stringResource(Res.string.settings_usage_counts)
  Row(
    modifier = modifier.widthIn(max = Theme.sizes.snackbarMaxWidth).fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(Theme.spacing.md),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      Res.string.intro_usage_counts,
      modifier = Modifier.weight(1f),
      color = look.text,
      style = Theme.typography.caption,
    )
    Switch(
      checked = on,
      onCheckedChange = { dispatcher(IntroAction.SetUsageCounts(it)) },
      contentDescription = label,
    )
  }
}

@Composable
private fun SkipRow(
  card: IntroCard,
  look: IntroLook,
  dispatcher: Dispatcher<IntroAction>,
) {
  Row(
    Modifier.fillMaxWidth().heightIn(min = Theme.sizes.controlSmall),
    horizontalArrangement = Arrangement.End,
  ) {
    if (card.canSkip) {
      Button(
        onClick = dispatcher.rememberRelay(IntroAction.Skip),
        variant = ButtonVariant.Outline,
        size = ButtonSize.Small,
      ) {
        Text(Res.string.intro_skip, color = look.text, maxLines = 1)
      }
    }
  }
}

@Composable
private fun IntroWords(
  card: IntroCard,
  page: Int,
  look: IntroLook,
  active: Boolean,
  modifier: Modifier = Modifier,
) {
  val steps = IntroCard.entries.size
  val title = stringResource(card.title)
  val sentence = stringResource(card.sentence)
  val description = stringResource(Res.string.intro_step_description, page + 1, steps, title, sentence)

  val rise = Theme.spacing.xl

  Column(
    modifier = modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = description },
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
  ) {
    Tag(
      text = stringResource(Res.string.intro_step, page + 1, steps),
      modifier = Modifier.rise(rememberRise(active, line = 1), rise),
      color = look.tag,
      tiltDegrees = look.tagTilt,
      outline = Theme.colors.shadow,
    )
    BoxWithConstraints(
      modifier = Modifier.fillMaxWidth().rise(rememberRise(active, line = 2), rise),
      contentAlignment = Alignment.Center,
    ) {
      ScreenTitle(
        text = title,
        color = look.text,
        style = rememberFittedStyle(title, Theme.typography.display, Theme.typography.title, constraints.maxWidth),
        echo = look.titleShadow,
        textAlign = TextAlign.Center,
      )
    }
    Text(
      text = sentence,
      modifier = Modifier.rise(rememberRise(active, line = 3), rise),
      color = look.text,
      style = Theme.typography.bodyLarge,
      textAlign = TextAlign.Center,
    )
  }
}

// Shrinks [style] to fit [text] on one line of [maxWidth], down to [smallest], below which it wraps.
@Composable
private fun rememberFittedStyle(
  text: String,
  style: TextStyle,
  smallest: TextStyle,
  maxWidth: Int,
): TextStyle {
  val measurer = rememberTextMeasurer()
  return remember(measurer, text, style, smallest, maxWidth) {
    val width = measurer.measure(text, style, softWrap = false, maxLines = 1).size.width
    val least = smallest.fontSize.value / style.fontSize.value
    val fit = if (width <= 0) 1f else (maxWidth.toFloat() / width).coerceIn(least, 1f)
    if (fit >= 1f) style else style.copy(fontSize = style.fontSize * fit, lineHeight = style.lineHeight * fit)
  }
}

@Composable
private fun rememberRise(
  active: Boolean,
  line: Int,
): Animatable<Float, *> =
  rememberArrival(active, tween(Motion.Slow, easing = Motion.EaseOut), delayMillis = line * RiseStagger)

private fun Modifier.rise(
  arrival: Animatable<Float, *>,
  distance: Dp,
): Modifier =
  graphicsLayer {
    translationY = (1f - arrival.value) * distance.toPx()
    alpha = arrival.value
  }

@Composable
internal fun IntroGroundBox(
  ground: IntroGround,
  modifier: Modifier,
  content: @Composable BoxScope.() -> Unit,
) {
  when (ground) {
    IntroGround.Yellow -> {
      GroundSurface(Ground.Takeover, modifier, content)
    }
    IntroGround.Ink -> {
      GroundSurface(Ground.Night, modifier, content)
    }
    IntroGround.Magenta -> {
      GroundSurface(Ground.Takeover, modifier) {
        Box(Modifier.fillMaxSize().background(Theme.colors.primary), content = content)
      }
    }
  }
}

private class PreviewIntro(
  val card: IntroCard,
  val usageCounts: Boolean? = null,
)

private class IntroProvider : PreviewParameterProvider<PreviewIntro> {
  override val values =
    IntroCard.entries.asSequence().map { PreviewIntro(it) } +
      sequenceOf(PreviewIntro(IntroCard.entries.last(), usageCounts = true))
}

// Freezes motion so each card is drawn at rest, not at the start of its arrival.
@Composable
private fun IntroScreenAtRest(intro: PreviewIntro) {
  PreviewTheme {
    CompositionLocalProvider(LocalMotionFrozen provides true) {
      IntroScreen(
        pagerState = rememberPagerState(initialPage = intro.card.ordinal) { IntroCard.entries.size },
        dispatcher = {},
        usageCounts = intro.usageCounts,
      )
    }
  }
}

@WindowPreviews
@Composable
private fun IntroScreenPreview(
  @PreviewParameter(IntroProvider::class) intro: PreviewIntro,
) {
  IntroScreenAtRest(intro)
}

@Preview(widthDp = PreviewSizes.LandscapeWidth, heightDp = PreviewSizes.LandscapeHeight)
@Composable
private fun IntroScreenLandscapePreview(
  @PreviewParameter(IntroProvider::class) intro: PreviewIntro,
) {
  IntroScreenAtRest(intro)
}

@LargeTextPreview
@Composable
private fun IntroScreenLargeTextPreview() {
  IntroScreenAtRest(PreviewIntro(IntroCard.entries.last(), usageCounts = true))
}
