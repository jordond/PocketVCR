package app.bekindrewind.feature.library.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import app.bekindrewind.core.domain.tape.Tape
import app.bekindrewind.feature.library.ui.ShelfAction
import app.bekindrewind.resources.Res
import app.bekindrewind.resources.shelf_missing_body
import app.bekindrewind.resources.shelf_missing_choose
import app.bekindrewind.resources.shelf_missing_keep
import app.bekindrewind.resources.shelf_missing_outside_body
import app.bekindrewind.resources.shelf_missing_remove
import app.bekindrewind.resources.shelf_missing_title
import app.bekindrewind.ui.kit.Button
import app.bekindrewind.ui.kit.ButtonVariant
import app.bekindrewind.ui.kit.Dialog
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberRelay
import org.jetbrains.compose.resources.stringResource

/** [outside] is a video that is not among the photos the app may see, so photos can be chosen. */
@Composable
internal fun MissingDialog(
  tape: Tape?,
  outside: Boolean,
  dispatcher: Dispatcher<ShelfAction>,
) {
  // The dialog keeps its words while it fades away.
  var shown by remember { mutableStateOf(tape) }
  var shownOutside by remember { mutableStateOf(outside) }
  if (tape != null) {
    shown = tape
    shownOutside = outside
  }

  Dialog(
    visible = tape != null,
    onDismiss = dispatcher.rememberRelay(ShelfAction.KeepMissing),
    title = stringResource(Res.string.shelf_missing_title),
    body = stringResource(if (shownOutside) Res.string.shelf_missing_outside_body else Res.string.shelf_missing_body),
  ) {
    Button(
      text = Res.string.shelf_missing_keep,
      onClick = dispatcher.rememberRelay(ShelfAction.KeepMissing),
      variant = ButtonVariant.Outline,
    )
    if (shownOutside) {
      Button(
        text = Res.string.shelf_missing_choose,
        onClick = dispatcher.rememberRelay(ShelfAction.ChoosePhotos),
        variant = ButtonVariant.Outline,
      )
    }
    Button(
      text = Res.string.shelf_missing_remove,
      onClick = { shown?.let { dispatcher(ShelfAction.Remove(it.id)) } },
    )
  }
}
