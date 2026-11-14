package com.pocketvcr.ui.kit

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
import com.pocketvcr.ui.theme.LocalContentColor
import com.pocketvcr.ui.theme.ShadowCast
import com.pocketvcr.ui.theme.Theme
import com.pocketvcr.ui.theme.offsetShadow

@Composable
fun Surface(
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

private class SurfaceCastProvider : PreviewParameterProvider<ShadowCast?> {
  override val values = sequenceOf(null, ShadowCast.Diagonal, ShadowCast.Below)
}

@Preview
@Composable
private fun SurfacePreview(
  @PreviewParameter(SurfaceCastProvider::class) cast: ShadowCast?,
) {
  Theme {
    Box(Modifier.background(Theme.colors.ground).padding(Theme.spacing.xl)) {
      Surface(
        elevation = if (cast != null) Theme.elevation.md else Theme.elevation.none,
        shadowCast = cast ?: ShadowCast.Diagonal,
      ) {
        Text("Surface", Modifier.padding(Theme.spacing.md))
      }
    }
  }
}
