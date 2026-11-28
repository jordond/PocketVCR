package com.pocketvcr

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.navigation3.runtime.NavKey
import com.pocketvcr.core.domain.membership.StandingPreset
import com.pocketvcr.core.platform.launch.LaunchSwitches
import com.pocketvcr.core.platform.review.StoreReviewEffect
import com.pocketvcr.di.appGraph
import com.pocketvcr.feature.library.navigation.ShelfRoute
import com.pocketvcr.ui.components.LocalHardwareSet
import com.pocketvcr.ui.components.hardware
import com.pocketvcr.ui.ktx.MotionClockProvider
import com.pocketvcr.ui.locals.LocalAnalytics
import com.pocketvcr.ui.locals.LocalMotionFrozen
import com.pocketvcr.ui.locals.LocalReducedMotion
import com.pocketvcr.ui.locals.rememberWindowClass
import com.pocketvcr.ui.navigation.AppFrame
import com.pocketvcr.ui.navigation.AppNavigation
import com.pocketvcr.ui.navigation.NoFrame
import com.pocketvcr.ui.theme.Theme
import dev.zacsweers.metrox.viewmodel.LocalMetroViewModelFactory
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import org.jetbrains.compose.reload.DevelopmentEntryPoint
import kotlin.time.Clock

@Composable
@Preview
@DevelopmentEntryPoint
fun App() {
  App(LaunchSwitches())
}

/**
 * [startRoute] is where the app opens, unless [featuresChooseStart] lets a feature choose first, as
 * the intro does on a first launch. The web app opens on its counter with no intro, inside its
 * [frame]; phones and desktop open on the shelf with none.
 */
@Composable
fun App(
  switches: LaunchSwitches,
  modifier: Modifier = Modifier,
  startRoute: NavKey = ShelfRoute,
  featuresChooseStart: Boolean = true,
  frame: AppFrame = NoFrame,
) {
  val graph = remember { appGraph() }
  val navigations = remember(graph) { graph.navigations.toList() }

  val reducedMotion by graph.reducedMotion.enabled.collectAsState()
  val settings by graph.settings.settings.collectAsState()
  LaunchedEffect(graph) {
    // Reports carry the Support ID, the same random ID RevenueCat has.
    graph.crashReporter.setUser(graph.membership.appUserId)
    // A UI automation run counts nothing.
    graph.analyticsRun.setAutomation(switches.automation)
    graph.reviewPrompter.setAutomation(switches.automation)
    // The store screenshots show everything owned: no price, lock or watermark.
    if (switches.ownsEverything) {
      graph.standingOverride.set(StandingPreset.Owner.standing(Clock.System.todayIn(TimeZone.currentSystemDefault())))
    }
    graph.appOpened.start()
    // Reading it builds it, which starts it watching the shelf for parts that are not ready.
    graph.prepareParts
    graph.shelfUpkeep.start()
    graph.soundEffects.prepare()
    // The deck's sounds follow the set that is chosen and what is owned.
    combine(graph.settings.settings, graph.membership.standing) { stored, standing -> stored.sounds(standing::owns) }
      .distinctUntilChanged()
      .collect { graph.soundEffects.use(it) }
  }

  LifecycleStartEffect(graph) {
    graph.appShown.shown()
    onStopOrDispose { graph.appShown.hidden() }
  }
  // Asked from the root, so a request made as the export screen leaves still reaches the store.
  StoreReviewEffect(graph.reviewPrompter.requests, graph.reviewPrompter::onAsked)

  CompositionLocalProvider(
    LocalMetroViewModelFactory provides graph.metroViewModelFactory,
    LocalReducedMotion provides reducedMotion,
    LocalMotionFrozen provides switches.automation,
    LocalHardwareSet provides settings.deckStyle.hardware,
    LocalAnalytics provides graph.analytics,
  ) {
    MotionClockProvider {
      Theme(window = rememberWindowClass()) {
        AppNavigation(
          navigations = navigations,
          startRoute = startRoute,
          modifier = modifier,
          featuresChooseStart = featuresChooseStart,
          frame = frame,
        )
      }
    }
  }
}
