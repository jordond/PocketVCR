package com.pocketvcr.ui.kit

import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import com.composeunstyled.DragIndication
import com.composeunstyled.Scrim
import com.composeunstyled.Sheet
import com.composeunstyled.SheetDetent
import com.composeunstyled.UnstyledModalBottomSheet
import com.composeunstyled.rememberModalBottomSheetState
import com.pocketvcr.ui.theme.LocalContentColor
import com.pocketvcr.ui.theme.Motion
import com.pocketvcr.ui.theme.Theme

/**
 * A sheet over the lower part of the screen. Without a [scrim] what is behind it keeps its own
 * colours, and a touch outside the sheet still dismisses it.
 */
@Composable
fun Sheet(
  visible: Boolean,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
  scrim: Boolean = true,
  content: @Composable ColumnScope.() -> Unit,
) {
  val state =
    rememberModalBottomSheetState(
      initialDetent = SheetDetent.Hidden,
      animationSpec = tween(Motion.Slow, easing = Motion.EaseOut),
    )
  LaunchedEffect(visible) {
    state.animateTo(if (visible) SheetDetent.FullyExpanded else SheetDetent.Hidden)
  }

  val colors = Theme.colors
  val shape = Theme.shapes.sheet

  UnstyledModalBottomSheet(
    state = state,
    onDismiss = onDismiss,
    overlay = {
      Scrim(
        scrimColor = if (scrim) colors.scrim else Color.Transparent,
        enter = ScrimDefaults.enter,
        exit = ScrimDefaults.exit,
      )
    },
  ) {
    Sheet(
      modifier =
        modifier
          .fillMaxWidth()
          .clip(shape)
          .background(colors.surface, shape)
          .border(Theme.borders.regular, colors.outline, shape),
    ) {
      CompositionLocalProvider(LocalContentColor provides colors.content) {
        Column(Modifier.fillMaxWidth()) {
          DragIndication(
            Modifier
              .align(Alignment.CenterHorizontally)
              .padding(top = Theme.spacing.sm, bottom = Theme.spacing.md)
              .size(Theme.sizes.sheetHandleWidth, Theme.borders.bold)
              .background(colors.outline, Theme.shapes.pill),
          )
          Column(
            modifier =
              Modifier
                .fillMaxWidth()
                .scrollUnderBars(rememberScrollState(), WindowInsetsSides.Bottom)
                .padding(start = Theme.spacing.screenSide, end = Theme.spacing.screenSide, bottom = Theme.spacing.xl),
            content = content,
          )
        }
      }
    }
  }
}

/** The sheet slides up from hidden, so a still preview shows it only once the preview is run. */
@Preview
@Composable
private fun SheetPreview() {
  Theme {
    Box(Modifier.fillMaxSize().background(Theme.colors.ground)) {
      Sheet(visible = true, onDismiss = {}) {
        Text("Picture", style = Theme.typography.title)
        Text("Tracking and wear are set here.", style = Theme.typography.bodyLarge)
      }
    }
  }
}
