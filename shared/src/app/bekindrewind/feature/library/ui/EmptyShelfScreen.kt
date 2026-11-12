package app.bekindrewind.feature.library.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.bekindrewind.resources.Res
import app.bekindrewind.resources.action_settings
import app.bekindrewind.resources.shelf_add
import app.bekindrewind.resources.shelf_empty_body
import app.bekindrewind.resources.shelf_empty_title
import app.bekindrewind.resources.shelf_kit_gallery
import app.bekindrewind.ui.icons.Icons
import app.bekindrewind.ui.kit.Button
import app.bekindrewind.ui.kit.ButtonSize
import app.bekindrewind.ui.kit.ButtonVariant
import app.bekindrewind.ui.kit.EmptyState
import app.bekindrewind.ui.kit.Ground
import app.bekindrewind.ui.kit.IconButton
import app.bekindrewind.ui.theme.Ground
import app.bekindrewind.ui.theme.Theme
import org.jetbrains.compose.resources.stringResource

/**
 * The shelf with no tapes on it (screens.md section 3), which is all of the shelf there is until
 * tapes are stored. It also leads to the kit gallery, which has no other way in yet.
 */
@Composable
internal fun EmptyShelfScreen(
  onAddVideo: () -> Unit,
  onOpenSettings: () -> Unit,
  onOpenGallery: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Ground(Ground.Paper, modifier = modifier.fillMaxSize()) {
    IconButton(
      icon = Icons.Settings,
      contentDescription = stringResource(Res.string.action_settings),
      onClick = onOpenSettings,
      modifier = Modifier.align(Alignment.TopEnd).safeDrawingPadding().padding(Theme.spacing.screenSide),
    )
    Column(
      modifier = Modifier.fillMaxSize().safeDrawingPadding(),
      verticalArrangement = Arrangement.spacedBy(Theme.spacing.md, Alignment.CenterVertically),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      EmptyState(
        title = stringResource(Res.string.shelf_empty_title),
        body = stringResource(Res.string.shelf_empty_body),
        action = {
          Button(
            text = Res.string.shelf_add,
            onClick = onAddVideo,
            size = ButtonSize.Large,
            leadingIcon = Icons.Add,
          )
        },
      )
      Button(
        text = Res.string.shelf_kit_gallery,
        onClick = onOpenGallery,
        variant = ButtonVariant.Outline,
        size = ButtonSize.Small,
      )
    }
  }
}
