package app.bekindrewind.ui.navigation

import androidx.navigation3.runtime.NavKey
import co.touchlab.kermit.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.seconds

internal val StartRouteTimeout = 2.seconds

private val StartRouteLog = Logger.withTag("StartRoute")

internal suspend fun Collection<FeatureNavigation>.chooseStartRoute(fallback: NavKey): NavKey =
  withTimeoutOrNull(StartRouteTimeout) {
    for (navigation in this@chooseStartRoute) navigation.startRouteOrNull()?.let { return@withTimeoutOrNull it }
    null
  } ?: fallback

private suspend fun FeatureNavigation.startRouteOrNull(): NavKey? =
  try {
    startRoute()
  } catch (failure: CancellationException) {
    throw failure
  } catch (failure: Exception) {
    StartRouteLog.w(failure) { "A navigation could not choose a start route" }
    null
  }
