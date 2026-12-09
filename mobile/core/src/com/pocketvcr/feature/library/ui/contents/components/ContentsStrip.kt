package com.pocketvcr.feature.library.ui.contents.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.tooling.preview.Preview
import com.pocketvcr.designsystem.icons.Icons
import com.pocketvcr.designsystem.kit.button.Button
import com.pocketvcr.designsystem.kit.button.ButtonSize
import com.pocketvcr.designsystem.kit.button.Icon
import com.pocketvcr.designsystem.kit.foundation.dashedOutline
import com.pocketvcr.designsystem.kit.layout.FootStrip
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.feature.library.ui.contents.TapeContentsAction
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.contents_action_add
import com.pocketvcr.resources.contents_drop_take_off
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberRelay

@Composable
internal fun ContentsStrip(
  dispatcher: Dispatcher<TapeContentsAction>,
  modifier: Modifier = Modifier,
) {
  FootStrip(modifier) {
    Box(Modifier.padding(horizontal = Theme.spacing.screenSide, vertical = Theme.spacing.md)) {
      ContentsAddVideos(dispatcher)
    }
  }
}

/**
 * Takes the place of "Add videos" while a block is held: letting the block go here takes its video off the tape.
 * It tells [drag] where it is, and lights up while the block is over it.
 */
@Composable
internal fun ContentsDropStrip(
  drag: StripDrag,
  modifier: Modifier = Modifier,
) {
  FootStrip(modifier) {
    Box(Modifier.padding(horizontal = Theme.spacing.screenSide, vertical = Theme.spacing.md)) {
      ContentsDropTarget(drag)
    }
  }
}

@Composable
internal fun ContentsDropTarget(
  drag: StripDrag,
  modifier: Modifier = Modifier,
) {
  val colors = Theme.colors
  val over = drag.over
  val tone = if (over) colors.onDanger else colors.danger
  DisposableEffect(drag) { onDispose { drag.target = null } }
  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .heightIn(min = Theme.sizes.controlLarge)
        .onGloballyPositioned { drag.target = it.boundsInWindow() }
        .background(if (over) colors.danger else colors.surface, Theme.shapes.pill)
        .dashedOutline(Theme.borders.regular, tone, Theme.shapes.pill, Theme.sizes.dashLength, Theme.sizes.dashGap)
        .padding(horizontal = Theme.spacing.md),
    horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs, Alignment.CenterHorizontally),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(Icons.Eject, tint = tone, size = Theme.sizes.iconSmall)
    Text(Res.string.contents_drop_take_off, color = tone, style = Theme.typography.button, maxLines = 1)
  }
}

@Composable
internal fun ContentsAddVideos(
  dispatcher: Dispatcher<TapeContentsAction>,
  modifier: Modifier = Modifier,
) {
  Button(
    text = Res.string.contents_action_add,
    onClick = dispatcher.rememberRelay(TapeContentsAction.AddVideos),
    modifier = modifier.fillMaxWidth(),
    size = ButtonSize.Large,
    leadingIcon = Icons.Add,
  )
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun ContentsStripPreview() {
  PreviewTheme(fillWindow = false) { ContentsStrip(dispatcher = {}) }
}

@LargeTextPreview
@Composable
private fun ContentsStripLargeTextPreview() {
  PreviewTheme(fillWindow = false) {
    ContentsStrip(dispatcher = {})
  }
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun ContentsDropStripPreview() {
  PreviewTheme(fillWindow = false) { ContentsDropStrip(drag = StripDrag()) }
}
