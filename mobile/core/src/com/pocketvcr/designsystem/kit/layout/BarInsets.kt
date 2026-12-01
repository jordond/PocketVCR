package com.pocketvcr.designsystem.kit.layout

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp

@Composable
internal fun Modifier.safePadding(sides: WindowInsetsSides): Modifier =
  windowInsetsPadding(WindowInsets.safeDrawing.only(sides))

/**
 * Pads [bars] inside the scroll, so the content starts and ends clear of them and passes under them
 * as it scrolls. A screen whose foot is held below the scroll pads the bottom bar there instead and
 * passes only [WindowInsetsSides.Top].
 */
@Composable
internal fun Modifier.scrollUnderBars(
  state: ScrollState,
  bars: WindowInsetsSides = WindowInsetsSides.Vertical,
): Modifier = safePadding(WindowInsetsSides.Horizontal).verticalScroll(state).safePadding(bars)

@Composable
internal fun bottomBarInset(): Dp =
  WindowInsets.safeDrawing
    .only(WindowInsetsSides.Bottom)
    .asPaddingValues()
    .calculateBottomPadding()

@Composable
internal fun topBarInset(): Dp =
  WindowInsets.safeDrawing
    .only(WindowInsetsSides.Top)
    .asPaddingValues()
    .calculateTopPadding()
