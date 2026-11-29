package com.pocketvcr.designsystem.kit.foundation

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.LocalColors
import com.pocketvcr.designsystem.theme.LocalContentColor
import com.pocketvcr.designsystem.theme.LocalGround
import com.pocketvcr.designsystem.theme.LocalNightGround
import com.pocketvcr.designsystem.theme.PressFill
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.designsystem.theme.colors

@Composable
internal fun GroundSurface(
  ground: Ground,
  modifier: Modifier = Modifier,
  content: @Composable BoxScope.() -> Unit,
) {
  ProvideGround(ground) {
    Box(modifier = modifier.background(Theme.colors.ground), content = content)
  }
}

/**
 * Puts [content] on [ground] without drawing it. A clickable in [content] with the default indication presses in
 * [ground]'s surface, and a night ground nested in it is not swapped. Draw print that keeps its own colours whatever
 * it stands on, such as a white card or a sleeve, in this.
 */
@Composable
internal fun ProvideGround(
  ground: Ground,
  content: @Composable () -> Unit,
) {
  // Only the outermost ground is swapped, so a night piece inside, like the fullscreen transport, keeps its night.
  val shown = if (ground == Ground.Night) LocalNightGround.current ?: ground else ground
  val colors = shown.colors
  CompositionLocalProvider(
    LocalNightGround provides null,
    LocalGround provides shown,
    LocalColors provides colors,
    LocalContentColor provides colors.content,
    LocalIndication provides remember(colors) { PressFill(colors.surface) },
    content = content,
  )
}

private class GroundProvider : PreviewParameterProvider<Ground> {
  override val values = Ground.entries.asSequence()
}

@Preview
@Composable
private fun GroundSurfacePreview(
  @PreviewParameter(GroundProvider::class) ground: Ground,
) {
  PreviewTheme(fillWindow = false) {
    GroundSurface(ground) {
      Text(ground.name, Modifier.padding(Theme.spacing.md), style = Theme.typography.title)
    }
  }
}

@LargeTextPreview
@Composable
private fun GroundSurfaceLargeTextPreview(
  @PreviewParameter(GroundProvider::class) ground: Ground,
) = GroundSurfacePreview(ground)
