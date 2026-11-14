package com.pocketvcr.ui.kit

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
import com.pocketvcr.ui.theme.Ground
import com.pocketvcr.ui.theme.LocalColors
import com.pocketvcr.ui.theme.LocalContentColor
import com.pocketvcr.ui.theme.LocalGround
import com.pocketvcr.ui.theme.PressFill
import com.pocketvcr.ui.theme.Theme
import com.pocketvcr.ui.theme.colors

@Composable
fun Ground(
  ground: Ground,
  modifier: Modifier = Modifier,
  content: @Composable BoxScope.() -> Unit,
) {
  val colors = ground.colors
  CompositionLocalProvider(
    LocalGround provides ground,
    LocalColors provides colors,
    LocalContentColor provides colors.content,
    LocalIndication provides remember(colors) { PressFill(colors.surface) },
  ) {
    Box(modifier = modifier.background(colors.ground), content = content)
  }
}

private class GroundProvider : PreviewParameterProvider<Ground> {
  override val values = Ground.entries.asSequence()
}

@Preview
@Composable
private fun GroundPreview(
  @PreviewParameter(GroundProvider::class) ground: Ground,
) {
  Theme {
    Ground(ground) {
      Text(ground.name, Modifier.padding(Theme.spacing.md), style = Theme.typography.title)
    }
  }
}
