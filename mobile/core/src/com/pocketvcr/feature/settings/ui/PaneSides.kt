package com.pocketvcr.feature.settings.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation3.runtime.contains
import androidx.navigation3.runtime.get
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.navigation.LocalSplitPane
import com.pocketvcr.navigation.PaneSide

@Composable
internal fun Modifier.paneSides(): Modifier {
  val edge = Theme.spacing.screenSide
  val between = Theme.sizes.paneSpacer / 2
  return when (LocalSplitPane.current?.side) {
    PaneSide.Start -> padding(start = edge, end = between)
    PaneSide.End -> padding(start = between, end = edge)
    null -> padding(horizontal = edge)
  }
}
