package app.bekindrewind.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import app.bekindrewind.resources.Res
import app.bekindrewind.resources.export_tag
import app.bekindrewind.ui.kit.Tag
import app.bekindrewind.ui.theme.Theme
import org.jetbrains.compose.resources.stringResource

private const val PercentOfFraction = 100

/** Shows an export that is running, and leads back to it when tapped. */
@Composable
fun ExportTag(
  fraction: Float,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val percent = (fraction.coerceIn(0f, 1f) * PercentOfFraction).toInt()
  Box(
    modifier = modifier.heightIn(min = Theme.sizes.touchTarget).clickable(role = Role.Button, onClick = onClick),
    contentAlignment = Alignment.Center,
  ) {
    Tag(text = stringResource(Res.string.export_tag, percent))
  }
}
