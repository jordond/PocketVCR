package com.pocketvcr.feature.intro.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.Dp
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.pocketvcr.feature.intro.ui.components.IntroCardBody
import com.pocketvcr.feature.intro.ui.components.PageDots
import com.pocketvcr.feature.intro.ui.components.PickVideoIllustration
import com.pocketvcr.feature.intro.ui.components.PopItInIllustration
import com.pocketvcr.feature.intro.ui.components.TakeItHomeIllustration
import com.pocketvcr.feature.intro.ui.components.rememberSkipMotion
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.intro_skip
import com.pocketvcr.resources.intro_step_description
import com.pocketvcr.ui.kit.Button
import com.pocketvcr.ui.kit.ButtonSize
import com.pocketvcr.ui.kit.ButtonVariant
import com.pocketvcr.ui.kit.Ground
import com.pocketvcr.ui.kit.Text
import com.pocketvcr.ui.locals.LocalAppNavigator
import com.pocketvcr.ui.locals.LocalMotionFrozen
import com.pocketvcr.ui.theme.Ground
import com.pocketvcr.ui.theme.Theme
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberDispatcher
import dev.stateholder.dispatcher.rememberRelay
import dev.zacsweers.metrox.viewmodel.metroViewModel
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun IntroScreen(model: IntroModel = metroViewModel()) {
  val navigator = LocalAppNavigator.current
  val pagerState = rememberPagerState { IntroCard.entries.size }
  val scope = rememberCoroutineScope()
  val skipMotion = rememberUpdatedState(rememberSkipMotion())

  val actions =
    remember(model, navigator, pagerState) {
      IntroActions(
        model = model,
        navigator = navigator,
        currentPage = { pagerState.currentPage },
        scrollTo = { page ->
          scope.launch {
            if (skipMotion.value) pagerState.scrollToPage(page) else pagerState.animateScrollToPage(page)
          }
        },
      )
    }
  val dispatcher = rememberDispatcher<IntroAction> { actions.handle(it) }

  NavigationBackHandler(
    state = rememberNavigationEventState(NavigationEventInfo.None),
    isBackEnabled = pagerState.currentPage > 0,
    onBackCompleted = dispatcher.rememberRelay(IntroAction.Back),
  )

  IntroScreen(pagerState = pagerState, dispatcher = dispatcher)
}

@Composable
internal fun IntroScreen(
  pagerState: PagerState,
  dispatcher: Dispatcher<IntroAction>,
  modifier: Modifier = Modifier,
) {
  HorizontalPager(state = pagerState, modifier = modifier.fillMaxSize()) { page ->
    IntroPage(
      card = IntroCard.entries[page],
      page = page,
      active = pagerState.currentPage == page,
      dispatcher = dispatcher,
    )
  }
}

@Composable
private fun IntroPage(
  card: IntroCard,
  page: Int,
  active: Boolean,
  dispatcher: Dispatcher<IntroAction>,
) {
  IntroGroundBox(card.ground, Modifier.fillMaxSize()) {
    val magenta = card.ground == IntroGround.Magenta
    val textColor = if (magenta) Theme.colors.onPrimary else Theme.colors.content
    val title = stringResource(card.title)
    val sentence = stringResource(card.sentence)
    val description =
      stringResource(Res.string.intro_step_description, page + 1, IntroCard.entries.size, title, sentence)

    BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
      val landscape = maxWidth > maxHeight
      Column(
        modifier =
          Modifier
            .align(Alignment.TopCenter)
            .fillMaxSize()
            .padding(horizontal = Theme.spacing.screenSide, vertical = Theme.spacing.md)
            .widthIn(max = if (landscape) Dp.Unspecified else Theme.sizes.snackbarMaxWidth),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Theme.spacing.md),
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
              Text(Res.string.intro_skip, color = textColor, maxLines = 1)
            }
          }
        }
        IntroCardBody(
          landscape = landscape,
          illustration = {
            when (card) {
              IntroCard.PickVideo -> PickVideoIllustration(active)
              IntroCard.PopItIn -> PopItInIllustration(active)
              IntroCard.TakeItHome -> TakeItHomeIllustration(active)
            }
          },
          words = {
            Text(title, color = textColor, style = Theme.typography.display, textAlign = TextAlign.Center)
            Text(sentence, color = textColor, style = Theme.typography.bodyLarge, textAlign = TextAlign.Center)
          },
          modifier = Modifier.weight(1f).clearAndSetSemantics { contentDescription = description },
        )
        PageDots(count = IntroCard.entries.size, selected = page, color = textColor)
        Button(
          text = card.button,
          onClick = dispatcher.rememberRelay(if (card.canSkip) IntroAction.Next else IntroAction.Finish),
          variant = if (magenta) ButtonVariant.Highlight else ButtonVariant.Primary,
          size = ButtonSize.Large,
          fullWidth = true,
        )
      }
    }
  }
}

@Composable
private fun IntroGroundBox(
  ground: IntroGround,
  modifier: Modifier,
  content: @Composable BoxScope.() -> Unit,
) {
  when (ground) {
    IntroGround.Yellow -> {
      Ground(Ground.Takeover, modifier, content)
    }
    IntroGround.Ink -> {
      Ground(Ground.Night, modifier, content)
    }
    IntroGround.Magenta -> {
      Ground(Ground.Takeover, modifier) {
        Box(Modifier.fillMaxSize().background(Theme.colors.primary), content = content)
      }
    }
  }
}

private class IntroCardProvider : PreviewParameterProvider<IntroCard> {
  override val values = IntroCard.entries.asSequence()
}

/** Motion is frozen so each illustration is drawn as it ends up, and not at the start of its arrival. */
@Preview
@Composable
private fun IntroScreenPreview(
  @PreviewParameter(IntroCardProvider::class) card: IntroCard,
) {
  Theme {
    CompositionLocalProvider(LocalMotionFrozen provides true) {
      IntroScreen(
        pagerState = rememberPagerState(initialPage = card.ordinal) { IntroCard.entries.size },
        dispatcher = {},
      )
    }
  }
}

@Preview(widthDp = 720, heightDp = 360)
@Composable
private fun IntroScreenLandscapePreview(
  @PreviewParameter(IntroCardProvider::class) card: IntroCard,
) {
  Theme {
    CompositionLocalProvider(LocalMotionFrozen provides true) {
      IntroScreen(
        pagerState = rememberPagerState(initialPage = card.ordinal) { IntroCard.entries.size },
        dispatcher = {},
      )
    }
  }
}
