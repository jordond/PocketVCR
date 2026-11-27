package com.pocketvcr.web

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontListFontFamily
import androidx.compose.ui.text.platform.SystemFont
import androidx.compose.ui.window.ComposeViewport
import com.pocketvcr.App
import com.pocketvcr.core.platform.launch.LaunchSwitches
import com.pocketvcr.feature.counter.navigation.CounterRoute
import com.pocketvcr.ui.theme.Theme
import com.pocketvcr.ui.web.LocalAppReady
import com.pocketvcr.ui.web.WebCounterFrame

/** The browser entry (`mobile/web`): the counter, in its frame, with no intro. */
@OptIn(ExperimentalComposeUiApi::class)
fun webMain() {
  ComposeViewport {
    CompositionLocalProvider(LocalAppReady provides ::pvAppReady) {
      App(
        switches = LaunchSwitches(),
        startRoute = CounterRoute,
        featuresChooseStart = false,
        frame = {
          top,
          content,
          ->
          WebCounterFrame(top, faceReady = Theme.typography.display.loaded(), content = content)
        },
      )
    }
  }
}

/**
 * Whether the display face has loaded. On web a font resource loads after the first frame, and until it has, the family
 * holds the stand-in that skiko carries, a [SystemFont].
 */
@OptIn(ExperimentalTextApi::class)
private fun TextStyle.loaded(): Boolean = (fontFamily as? FontListFontFamily)?.fonts?.none { it is SystemFont } ?: true

/**
 * Tells the page the first frame is drawn, so its loading screen can go. The page defines
 * `window.pvAppReady`; under the toolchain's own page, as in a dev run, there is none and nothing happens.
 */
private fun pvAppReady(): Unit = js("{ if (typeof window.pvAppReady === 'function') window.pvAppReady(); }")
