package app.bekindrewind.feature.intro.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import app.bekindrewind.ui.theme.Theme

@Composable
internal fun PageDots(
  count: Int,
  selected: Int,
  color: Color,
  modifier: Modifier = Modifier,
) {
  val shape = Theme.shapes.circle
  Row(
    modifier = modifier.clearAndSetSemantics {},
    horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    repeat(count) { index ->
      Box(
        Modifier
          .size(Theme.spacing.sm)
          .border(Theme.borders.thin, color, shape)
          .background(if (index == selected) color else Color.Transparent, shape),
      )
    }
  }
}
