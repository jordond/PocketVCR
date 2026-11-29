package com.pocketvcr.designsystem.kit.foundation

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.Dp
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.LocalContentColor
import com.pocketvcr.designsystem.theme.ShadowCast
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.designsystem.theme.offsetShadow

@Composable
internal fun Surface(
  modifier: Modifier = Modifier,
  shape: Shape = Theme.shapes.sm,
  color: Color = Theme.colors.surface,
  contentColor: Color = Theme.colors.contentFor(color),
  borderWidth: Dp = Theme.borders.regular,
  borderColor: Color = Theme.colors.outline,
  elevation: Dp = Theme.elevation.none,
  shadowColor: Color = Theme.colors.shadow,
  shadowCast: ShadowCast = ShadowCast.Diagonal,
  content: @Composable BoxScope.() -> Unit,
) {
  CompositionLocalProvider(LocalContentColor provides contentColor) {
    Box(
      modifier =
        modifier
          .offsetShadow(elevation, shape, shadowColor, shadowCast)
          .clip(shape)
          .background(color, shape)
          .border(borderWidth, borderColor, shape),
      propagateMinConstraints = true,
      content = content,
    )
  }
}

private class PreviewSurface(
  val cast: ShadowCast? = null,
  val ground: Ground = Ground.Paper,
)

private class SurfaceProvider : PreviewParameterProvider<PreviewSurface> {
  override val values =
    sequenceOf(
      PreviewSurface(),
      PreviewSurface(ShadowCast.Diagonal),
      PreviewSurface(ShadowCast.Below),
      PreviewSurface(ShadowCast.Diagonal, ground = Ground.Night),
      PreviewSurface(ShadowCast.Diagonal, ground = Ground.Counter),
    )
}

@Preview
@Composable
private fun SurfacePreview(
  @PreviewParameter(SurfaceProvider::class) surface: PreviewSurface,
) {
  PreviewTheme(surface.ground, fillWindow = false) {
    Surface(
      elevation = if (surface.cast != null) Theme.elevation.md else Theme.elevation.none,
      shadowCast = surface.cast ?: ShadowCast.Diagonal,
    ) {
      Text("Lake weekend", Modifier.padding(Theme.spacing.md))
    }
  }
}

@LargeTextPreview
@Composable
private fun SurfaceLargeTextPreview(
  @PreviewParameter(SurfaceProvider::class) surface: PreviewSurface,
) = SurfacePreview(surface)
