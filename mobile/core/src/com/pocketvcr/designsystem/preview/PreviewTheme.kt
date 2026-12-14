package com.pocketvcr.designsystem.preview

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.LocalHoliday
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.designsystem.window.WindowClass

/**
 * Wraps every preview: sets the window class from the preview's size, fills [ground], and applies [fontScale] where
 * one is given. A screen fills the window. A component passes [fillWindow] false to wrap its content on a padded
 * patch of [ground]. [holiday] turns on the holiday theme's print.
 */
@Composable
internal fun PreviewTheme(
  ground: Ground = Ground.Paper,
  fontScale: Float? = null,
  fillWindow: Boolean = true,
  holiday: Boolean = false,
  content: @Composable () -> Unit,
) {
  val density = LocalDensity.current
  val scaled = if (fontScale == null) density else Density(density.density, fontScale)
  CompositionLocalProvider(LocalDensity provides scaled, LocalHoliday provides holiday) {
    BoxWithConstraints(if (fillWindow) Modifier.fillMaxSize() else Modifier) {
      Theme(ground = ground, window = WindowClass.of(maxWidth.value, maxHeight.value)) {
        val groundFill = Modifier.background(Theme.colors.ground)
        Box(
          if (fillWindow) Modifier.fillMaxSize().then(groundFill) else groundFill.padding(Theme.spacing.md),
        ) { content() }
      }
    }
  }
}
