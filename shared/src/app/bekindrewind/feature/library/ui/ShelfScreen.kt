package app.bekindrewind.feature.library.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import app.bekindrewind.core.domain.tape.Tape
import app.bekindrewind.core.domain.tape.TapeId
import app.bekindrewind.core.platform.files.rememberVideoPicker
import app.bekindrewind.resources.Res
import app.bekindrewind.resources.action_settings
import app.bekindrewind.resources.shelf_add
import app.bekindrewind.resources.shelf_empty_body
import app.bekindrewind.resources.shelf_empty_title
import app.bekindrewind.resources.shelf_failed_body
import app.bekindrewind.resources.shelf_failed_retry
import app.bekindrewind.resources.shelf_failed_title
import app.bekindrewind.resources.shelf_kit_gallery
import app.bekindrewind.resources.shelf_loading
import app.bekindrewind.resources.shelf_removed
import app.bekindrewind.resources.shelf_removed_undo
import app.bekindrewind.resources.shelf_title
import app.bekindrewind.resources.tape_action_play
import app.bekindrewind.resources.tape_action_remove
import app.bekindrewind.resources.tape_action_remove_note
import app.bekindrewind.ui.components.TapeSleeve
import app.bekindrewind.ui.icons.Icons
import app.bekindrewind.ui.kit.Button
import app.bekindrewind.ui.kit.ButtonSize
import app.bekindrewind.ui.kit.ButtonVariant
import app.bekindrewind.ui.kit.EmptyState
import app.bekindrewind.ui.kit.Ground
import app.bekindrewind.ui.kit.IconButton
import app.bekindrewind.ui.kit.Sheet
import app.bekindrewind.ui.kit.Spinner
import app.bekindrewind.ui.kit.Text
import app.bekindrewind.ui.kit.snackbar.SnackbarDuration
import app.bekindrewind.ui.kit.snackbar.SnackbarHostState
import app.bekindrewind.ui.kit.snackbar.SnackbarMessage
import app.bekindrewind.ui.kit.snackbar.SnackbarProvider
import app.bekindrewind.ui.locals.LocalAppNavigator
import app.bekindrewind.ui.theme.Ground
import app.bekindrewind.ui.theme.Theme
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberDispatcher
import dev.stateholder.dispatcher.rememberRelay
import dev.stateholder.extensions.HandleEvents
import dev.stateholder.extensions.collectAsState
import dev.zacsweers.metrox.viewmodel.metroViewModel
import kotlinx.datetime.TimeZone
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun ShelfScreen(model: ShelfModel = metroViewModel()) {
  val navigator = LocalAppNavigator.current
  val state by model.collectAsState()
  val picker = rememberVideoPicker(model::add)
  val snackbars = remember { SnackbarHostState() }
  val zone = remember { TimeZone.currentSystemDefault() }
  val removed = stringResource(Res.string.shelf_removed)
  val undo = stringResource(Res.string.shelf_removed_undo)

  HandleEvents(model) { event ->
    when (event) {
      is ShelfModel.Event.Play -> {
        navigator.toPlayer(event.video)
      }
      is ShelfModel.Event.Removed -> {
        snackbars.show(
          SnackbarMessage(
            text = removed,
            actionLabel = undo,
            onAction = { model.restore(event.tape) },
            duration = SnackbarDuration.Long,
            onLapse = { model.discard(event.tape) },
          ),
        )
      }
    }
  }

  val dispatcher =
    rememberDispatcher<ShelfAction> { action ->
      when (action) {
        ShelfAction.AddVideo -> picker.pick()
        ShelfAction.OpenSettings -> navigator.toSettings()
        ShelfAction.OpenGallery -> navigator.toKitGallery()
        is ShelfAction.Play -> model.play(action.id)
        is ShelfAction.OpenActions -> model.openActions(action.id)
        ShelfAction.CloseActions -> model.closeActions()
        is ShelfAction.Remove -> model.remove(action.id)
        ShelfAction.Retry -> model.retry()
      }
    }

  SnackbarProvider(modifier = Modifier.fillMaxSize(), state = snackbars) {
    ShelfScreen(
      content =
        when {
          state.phase == ShelfModel.Phase.Failed -> ShelfContent.Failed
          state.spinner -> ShelfContent.Spinner
          state.phase == ShelfModel.Phase.Loading -> ShelfContent.Blank
          state.tapes.isEmpty() -> ShelfContent.Empty
          else -> ShelfContent.Tapes
        },
      tapes = state.tapes,
      pictures = state.pictures,
      actionsFor = state.actionsFor,
      zone = zone,
      dispatcher = dispatcher,
    )
  }
}

/** What fills the shelf under its header (screens.md section 3, "States"). */
internal enum class ShelfContent { Blank, Spinner, Empty, Tapes, Failed }

/**
 * The shelf as it is built so far: the stored tapes, newest first, with their label pictures, play
 * and remove. The sort control, stickers and the missing state are not here yet.
 */
@Composable
internal fun ShelfScreen(
  content: ShelfContent,
  tapes: List<Tape>,
  pictures: Map<TapeId, ImageBitmap>,
  actionsFor: Tape?,
  zone: TimeZone,
  dispatcher: Dispatcher<ShelfAction>,
  modifier: Modifier = Modifier,
) {
  Ground(Ground.Paper, modifier = modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
      Header(dispatcher)
      Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
        when (content) {
          ShelfContent.Blank -> Unit
          ShelfContent.Spinner -> Spinner(contentDescription = stringResource(Res.string.shelf_loading))
          ShelfContent.Empty -> EmptyShelf(dispatcher)
          ShelfContent.Tapes -> TapeGrid(tapes, pictures, zone, dispatcher)
          ShelfContent.Failed -> FailedShelf(dispatcher)
        }
      }
    }
    TapeActionsSheet(actionsFor, zone, dispatcher)
  }
}

@Composable
private fun Header(dispatcher: Dispatcher<ShelfAction>) {
  Row(
    modifier = Modifier.fillMaxWidth().padding(horizontal = Theme.spacing.screenSide, vertical = Theme.spacing.md),
    horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(Res.string.shelf_title, modifier = Modifier.weight(1f), style = Theme.typography.display)
    IconButton(
      icon = Icons.Settings,
      contentDescription = stringResource(Res.string.action_settings),
      onClick = dispatcher.rememberRelay(ShelfAction.OpenSettings),
    )
  }
}

/** It also leads to the kit gallery, which has no other way in. */
@Composable
private fun EmptyShelf(dispatcher: Dispatcher<ShelfAction>) {
  Column(
    verticalArrangement = Arrangement.spacedBy(Theme.spacing.md),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    EmptyState(
      title = stringResource(Res.string.shelf_empty_title),
      body = stringResource(Res.string.shelf_empty_body),
      action = {
        Button(
          text = Res.string.shelf_add,
          onClick = dispatcher.rememberRelay(ShelfAction.AddVideo),
          size = ButtonSize.Large,
          leadingIcon = Icons.Add,
        )
      },
    )
    Button(
      text = Res.string.shelf_kit_gallery,
      onClick = dispatcher.rememberRelay(ShelfAction.OpenGallery),
      variant = ButtonVariant.Outline,
      size = ButtonSize.Small,
    )
  }
}

@Composable
private fun FailedShelf(dispatcher: Dispatcher<ShelfAction>) {
  EmptyState(
    title = stringResource(Res.string.shelf_failed_title),
    body = stringResource(Res.string.shelf_failed_body),
    action = {
      Button(text = Res.string.shelf_failed_retry, onClick = dispatcher.rememberRelay(ShelfAction.Retry))
    },
  )
}

@Composable
private fun TapeGrid(
  tapes: List<Tape>,
  pictures: Map<TapeId, ImageBitmap>,
  zone: TimeZone,
  dispatcher: Dispatcher<ShelfAction>,
) {
  val side = Theme.spacing.screenSide
  val underButton = Theme.sizes.controlLarge + Theme.spacing.md + Theme.spacing.xl

  BoxWithConstraints(Modifier.fillMaxSize()) {
    LazyVerticalGrid(
      columns = GridCells.Fixed(shelfColumns(maxWidth)),
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(start = side, top = Theme.spacing.xs, end = side, bottom = underButton),
      verticalArrangement = Arrangement.spacedBy(Theme.spacing.sleeveGap),
      horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sleeveGap),
    ) {
      itemsIndexed(tapes, key = { _, tape -> tape.id.value }) { position, tape ->
        val made = remember(tape.addedAt, zone) { tape.addedAt.toTapeDate(zone) }
        val openActions = { dispatcher(ShelfAction.OpenActions(tape.id)) }
        TapeSleeve(
          name = tape.name ?: made.date(),
          secondLine = if (tape.name == null) made.moment() else made.date(),
          duration = tape.duration.tapeLength(),
          sleeveColor = sleeveColorAt(position, tapes.size),
          onClick = { dispatcher(ShelfAction.Play(tape.id)) },
          onLongClick = openActions,
          onMoreClick = openActions,
          thumbnail = pictures[tape.id]?.let { picture -> { LabelPicture(picture) } },
        )
      }
    }
    Box(
      modifier =
        Modifier
          .align(Alignment.BottomCenter)
          .fillMaxWidth()
          .background(Brush.verticalGradient(listOf(Color.Transparent, Theme.colors.ground)))
          .padding(start = side, top = Theme.spacing.xl, end = side, bottom = Theme.spacing.md),
    ) {
      Button(
        text = Res.string.shelf_add,
        onClick = dispatcher.rememberRelay(ShelfAction.AddVideo),
        size = ButtonSize.Large,
        fullWidth = true,
        leadingIcon = Icons.Add,
      )
    }
  }
}

@Composable
private fun shelfColumns(width: Dp): Int =
  when {
    width >= Theme.sizes.shelfFourColumns -> WideColumns
    width >= Theme.sizes.shelfThreeColumns -> MediumColumns
    else -> NarrowColumns
  }

private const val NarrowColumns = 2
private const val MediumColumns = 3
private const val WideColumns = 4

@Composable
private fun TapeActionsSheet(
  tape: Tape?,
  zone: TimeZone,
  dispatcher: Dispatcher<ShelfAction>,
) {
  // The sheet keeps showing the tape it was opened for while it slides away.
  var shown by remember { mutableStateOf(tape) }
  if (tape != null) shown = tape

  Sheet(visible = tape != null, onDismiss = dispatcher.rememberRelay(ShelfAction.CloseActions)) {
    val current = shown ?: return@Sheet
    Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm)) {
      Text(current.name ?: current.addedAt.toTapeDate(zone).date(), style = Theme.typography.title)
      Button(
        text = Res.string.tape_action_play,
        onClick = { dispatcher(ShelfAction.Play(current.id)) },
        fullWidth = true,
        leadingIcon = Icons.Play,
      )
      Button(
        text = Res.string.tape_action_remove,
        onClick = { dispatcher(ShelfAction.Remove(current.id)) },
        variant = ButtonVariant.Outline,
        fullWidth = true,
      )
      Text(
        Res.string.tape_action_remove_note,
        color = Theme.colors.contentMuted,
        style = Theme.typography.caption,
      )
    }
  }
}

@Composable
private fun LabelPicture(picture: ImageBitmap) {
  Image(bitmap = picture, contentDescription = null, contentScale = ContentScale.Crop)
}
