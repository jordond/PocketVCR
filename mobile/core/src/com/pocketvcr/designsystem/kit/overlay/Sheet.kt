package com.pocketvcr.designsystem.kit.overlay

import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.composeunstyled.DragIndication
import com.composeunstyled.ModalBottomSheetState
import com.composeunstyled.Scrim
import com.composeunstyled.Sheet
import com.composeunstyled.SheetDetent
import com.composeunstyled.UnstyledModalBottomSheet
import com.composeunstyled.rememberModalBottomSheetState
import com.pocketvcr.designsystem.kit.foundation.ScrimDefaults
import com.pocketvcr.designsystem.kit.layout.scrollUnderBars
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.LocalContentColor
import com.pocketvcr.designsystem.theme.Motion
import com.pocketvcr.designsystem.theme.Theme
import kotlinx.coroutines.flow.dropWhile
import kotlinx.coroutines.flow.first

/**
 * Without a [scrim] what is behind keeps its colours, and a touch outside still dismisses the sheet. A [header]
 * stays put while the content scrolls under it.
 */
@Composable
internal fun Sheet(
  visible: Boolean,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
  scrim: Boolean = true,
  header: (@Composable () -> Unit)? = null,
  content: @Composable ColumnScope.() -> Unit,
) {
  val state = rememberUnsavedSheetState()
  LaunchedEffect(visible) {
    state.animateTo(if (visible) SheetDetent.FullyExpanded else SheetDetent.Hidden)
  }
  // A back gesture can put the sheet away without a word, so a sheet that comes to rest hidden while it is
  // still meant to show is reported as dismissed.
  val dismiss by rememberUpdatedState(onDismiss)
  LaunchedEffect(state, visible) {
    if (!visible) return@LaunchedEffect
    snapshotFlow { state.isIdle && state.currentDetent == SheetDetent.Hidden }.dropWhile { it }.first { it }
    dismiss()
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
          if (header != null) {
            Box(
              Modifier
                .fillMaxWidth()
                .padding(start = Theme.spacing.screenSide, end = Theme.spacing.screenSide, bottom = Theme.spacing.sm),
            ) {
              header()
            }
          }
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

/**
 * Keeps the sheet's place out of the saved state. A screen left while its sheet slides away would otherwise come
 * back with the sheet up: under a back gesture, which shows that screen early, the sheet takes the gesture and the
 * screen on top stays. [Sheet] is told when to show, so it has no place of its own to bring back.
 */
@Composable
private fun rememberUnsavedSheetState(): ModalBottomSheetState {
  var state: ModalBottomSheetState? = null
  CompositionLocalProvider(LocalSaveableStateRegistry provides null) {
    state =
      rememberModalBottomSheetState(
        initialDetent = SheetDetent.Hidden,
        animationSpec = tween(Motion.Slow, easing = Motion.EaseOut),
      )
  }
  return checkNotNull(state)
}

private class PreviewSheet(
  val scrim: Boolean = true,
  val ground: Ground = Ground.Paper,
)

private class SheetProvider : PreviewParameterProvider<PreviewSheet> {
  override val values =
    sequenceOf(
      PreviewSheet(),
      PreviewSheet(scrim = false),
      PreviewSheet(ground = Ground.Night),
      PreviewSheet(ground = Ground.Aisle),
    )
}

// The sheet slides up from hidden, so a still preview shows it only once the preview is run.
@Preview
@Composable
private fun SheetPreview(
  @PreviewParameter(SheetProvider::class) sheet: PreviewSheet,
) {
  PreviewTheme(sheet.ground) {
    Sheet(visible = true, onDismiss = {}, scrim = sheet.scrim) {
      Text("Picture", style = Theme.typography.title)
      Text("Tracking and wear are set here.", style = Theme.typography.bodyLarge)
    }
  }
}

@LargeTextPreview
@Composable
private fun SheetLargeTextPreview(
  @PreviewParameter(SheetProvider::class) sheet: PreviewSheet,
) = SheetPreview(sheet)
