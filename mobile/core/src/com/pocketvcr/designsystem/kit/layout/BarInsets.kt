package com.pocketvcr.designsystem.kit.layout

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.waterfall
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp

/**
 * Gives the bars and the display cutout, but not the keyboard. A screen opened while another app's keyboard
 * is closing would otherwise lift its foot to the keyboard and drop it back as the keyboard goes.
 */
internal val WindowInsets.Companion.safeBars: WindowInsets
  @Composable get() = systemBars.union(displayCutout).union(waterfall)

/**
 * Pads [sides] clear of the bars. A screen with a text field pads for the keyboard itself.
 */
@Composable
internal fun Modifier.safePadding(sides: WindowInsetsSides): Modifier =
  windowInsetsPadding(WindowInsets.safeBars.only(sides))

/**
 * Pads [bars] inside the scroll, so the content starts and ends clear of them and passes under them
 * as it scrolls. It pads the keyboard too, so a text field in the scroll can scroll clear of it. A
 * screen whose foot is held below the scroll pads the bottom bar there instead and passes only
 * [WindowInsetsSides.Top].
 */
@Composable
internal fun Modifier.scrollUnderBars(
  state: ScrollState,
  bars: WindowInsetsSides = WindowInsetsSides.Vertical,
): Modifier =
  safePadding(WindowInsetsSides.Horizontal)
    .verticalScroll(state)
    .windowInsetsPadding(WindowInsets.safeDrawing.only(bars))

@Composable
internal fun bottomBarInset(): Dp =
  WindowInsets.safeBars
    .only(WindowInsetsSides.Bottom)
    .asPaddingValues()
    .calculateBottomPadding()

@Composable
internal fun topBarInset(): Dp =
  WindowInsets.safeBars
    .only(WindowInsetsSides.Top)
    .asPaddingValues()
    .calculateTopPadding()
