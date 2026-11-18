package com.pocketvcr.ui.kit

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

/** Keeps clear of the system bars and display cutouts on the given [sides] only. */
@Composable
fun Modifier.safePadding(sides: WindowInsetsSides): Modifier = windowInsetsPadding(WindowInsets.safeDrawing.only(sides))

/**
 * Scrolls a column under the system bars rather than stopping at them. The sides keep clear of the
 * bars and cutouts outside the scroll, but the [bars] are padded inside it, so the content starts
 * and ends clear of them and passes under them as it scrolls. A screen whose foot is held below the
 * scroll pads the bottom bar there instead and passes only [WindowInsetsSides.Top].
 */
@Composable
fun Modifier.scrollUnderBars(
  state: ScrollState,
  bars: WindowInsetsSides = WindowInsetsSides.Vertical,
): Modifier = safePadding(WindowInsetsSides.Horizontal).verticalScroll(state).safePadding(bars)

/** The height of the bottom system bar, for a lazy list's content padding, so its last items scroll clear of it. */
@Composable
fun bottomBarInset(): Dp =
  WindowInsets.safeDrawing
    .only(WindowInsetsSides.Bottom)
    .asPaddingValues()
    .calculateBottomPadding()
