package com.pocketvcr.feature.gallery.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.gallery_button_add
import com.pocketvcr.resources.gallery_checkbox_stereo
import com.pocketvcr.resources.gallery_checkbox_tracking
import com.pocketvcr.resources.gallery_dialog_body
import com.pocketvcr.resources.gallery_dialog_erase
import com.pocketvcr.resources.gallery_dialog_keep
import com.pocketvcr.resources.gallery_dialog_title
import com.pocketvcr.resources.gallery_empty_body
import com.pocketvcr.resources.gallery_empty_title
import com.pocketvcr.resources.gallery_field_error
import com.pocketvcr.resources.gallery_field_error_label
import com.pocketvcr.resources.gallery_field_hand_label
import com.pocketvcr.resources.gallery_field_hand_value
import com.pocketvcr.resources.gallery_field_label
import com.pocketvcr.resources.gallery_field_placeholder
import com.pocketvcr.resources.gallery_menu_eject
import com.pocketvcr.resources.gallery_menu_fullscreen
import com.pocketvcr.resources.gallery_menu_rename
import com.pocketvcr.resources.gallery_overlay_dialog
import com.pocketvcr.resources.gallery_overlay_menu
import com.pocketvcr.resources.gallery_overlay_panel
import com.pocketvcr.resources.gallery_overlay_sheet
import com.pocketvcr.resources.gallery_overlay_snackbar
import com.pocketvcr.resources.gallery_progress_copy
import com.pocketvcr.resources.gallery_progress_loading
import com.pocketvcr.resources.gallery_radio_group
import com.pocketvcr.resources.gallery_section_empty
import com.pocketvcr.resources.gallery_section_fields
import com.pocketvcr.resources.gallery_section_overlays
import com.pocketvcr.resources.gallery_section_progress
import com.pocketvcr.resources.gallery_section_segmented
import com.pocketvcr.resources.gallery_section_slider
import com.pocketvcr.resources.gallery_section_stickers
import com.pocketvcr.resources.gallery_section_swatches
import com.pocketvcr.resources.gallery_section_toggles
import com.pocketvcr.resources.gallery_sheet_body
import com.pocketvcr.resources.gallery_sheet_done
import com.pocketvcr.resources.gallery_sheet_title
import com.pocketvcr.resources.gallery_slider_tracking
import com.pocketvcr.resources.gallery_snackbar_action
import com.pocketvcr.resources.gallery_snackbar_message
import com.pocketvcr.resources.gallery_speed_extended
import com.pocketvcr.resources.gallery_speed_long
import com.pocketvcr.resources.gallery_speed_standard
import com.pocketvcr.resources.gallery_sticker_kind
import com.pocketvcr.resources.gallery_sticker_pick
import com.pocketvcr.resources.gallery_switch_auto_play
import com.pocketvcr.resources.gallery_switch_auto_rewind
import com.pocketvcr.resources.gallery_view_grid
import com.pocketvcr.resources.gallery_view_recent
import com.pocketvcr.resources.gallery_view_shelf
import com.pocketvcr.resources.sleeve_color_ink
import com.pocketvcr.resources.sleeve_color_lime
import com.pocketvcr.resources.sleeve_color_magenta
import com.pocketvcr.resources.sleeve_color_orange
import com.pocketvcr.resources.sleeve_color_picker
import com.pocketvcr.resources.sleeve_color_teal
import com.pocketvcr.resources.sleeve_color_yellow
import com.pocketvcr.ui.icons.Icons
import com.pocketvcr.ui.kit.AnchoredPanel
import com.pocketvcr.ui.kit.Button
import com.pocketvcr.ui.kit.ButtonSize
import com.pocketvcr.ui.kit.ButtonVariant
import com.pocketvcr.ui.kit.Checkbox
import com.pocketvcr.ui.kit.Dialog
import com.pocketvcr.ui.kit.DropdownMenu
import com.pocketvcr.ui.kit.DropdownMenuItem
import com.pocketvcr.ui.kit.EmptyState
import com.pocketvcr.ui.kit.ProgressBar
import com.pocketvcr.ui.kit.RadioGroup
import com.pocketvcr.ui.kit.SegmentedControl
import com.pocketvcr.ui.kit.Sheet
import com.pocketvcr.ui.kit.Slider
import com.pocketvcr.ui.kit.Spinner
import com.pocketvcr.ui.kit.Sticker
import com.pocketvcr.ui.kit.SwatchPicker
import com.pocketvcr.ui.kit.Switch
import com.pocketvcr.ui.kit.Text
import com.pocketvcr.ui.kit.TextField
import com.pocketvcr.ui.kit.TextFieldVariant
import com.pocketvcr.ui.kit.panelAnchor
import com.pocketvcr.ui.kit.rememberPanelAnchor
import com.pocketvcr.ui.kit.snackbar.LocalSnackbarProvider
import com.pocketvcr.ui.theme.SleeveColor
import com.pocketvcr.ui.theme.Theme
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private const val SampleProgress = 0.62f
private const val SampleTracking = 0.4f
private const val StickerTiltRight = 6f

private enum class TapeSpeed(
  val label: StringResource,
) {
  Standard(Res.string.gallery_speed_standard),
  Long(Res.string.gallery_speed_long),
  Extended(Res.string.gallery_speed_extended),
}

private enum class ShelfView(
  val label: StringResource,
) {
  Shelf(Res.string.gallery_view_shelf),
  Grid(Res.string.gallery_view_grid),
  Recent(Res.string.gallery_view_recent),
}

internal val SleeveColor.label: StringResource
  get() =
    when (this) {
      SleeveColor.Magenta -> Res.string.sleeve_color_magenta
      SleeveColor.Teal -> Res.string.sleeve_color_teal
      SleeveColor.Yellow -> Res.string.sleeve_color_yellow
      SleeveColor.InkSoft -> Res.string.sleeve_color_ink
      SleeveColor.Orange -> Res.string.sleeve_color_orange
      SleeveColor.Lime -> Res.string.sleeve_color_lime
    }

@Composable
internal fun FieldSamples() {
  SampleGroup(Res.string.gallery_section_fields) {
    val name = rememberTextFieldState()
    val date = rememberTextFieldState()
    val hand = rememberTextFieldState(stringResource(Res.string.gallery_field_hand_value))
    Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.md)) {
      TextField(
        state = name,
        label = stringResource(Res.string.gallery_field_label),
        placeholder = stringResource(Res.string.gallery_field_placeholder),
      )
      TextField(
        state = date,
        label = stringResource(Res.string.gallery_field_error_label),
        error = stringResource(Res.string.gallery_field_error),
      )
      TextField(
        state = hand,
        label = stringResource(Res.string.gallery_field_hand_label),
        variant = TextFieldVariant.Hand,
      )
    }
  }
}

@Composable
internal fun LabelledControl(
  label: StringResource,
  control: @Composable () -> Unit,
) {
  Row(
    horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    control()
    Text(label)
  }
}

@Composable
internal fun ToggleSamples() {
  SampleGroup(Res.string.gallery_section_toggles) {
    var autoRewind by remember { mutableStateOf(true) }
    var autoPlay by remember { mutableStateOf(false) }
    var stereo by remember { mutableStateOf(true) }
    var tracking by remember { mutableStateOf(false) }
    var speed by remember { mutableStateOf(TapeSpeed.Standard) }

    SampleRow {
      LabelledControl(Res.string.gallery_switch_auto_rewind) {
        Switch(checked = autoRewind, onCheckedChange = { autoRewind = it })
      }
      LabelledControl(Res.string.gallery_switch_auto_play) {
        Switch(checked = autoPlay, onCheckedChange = { autoPlay = it })
      }
    }
    SampleRow {
      LabelledControl(Res.string.gallery_checkbox_stereo) {
        Checkbox(checked = stereo, onCheckedChange = { stereo = it })
      }
      LabelledControl(Res.string.gallery_checkbox_tracking) {
        Checkbox(checked = tracking, onCheckedChange = { tracking = it })
      }
    }
    RadioGroup(
      value = speed,
      onValueChange = { speed = it },
      options = TapeSpeed.entries,
      contentDescription = stringResource(Res.string.gallery_radio_group),
      label = { stringResource(it.label) },
    )
  }
}

@Composable
internal fun SliderSamples() {
  SampleGroup(Res.string.gallery_section_slider) {
    var tracking by remember { mutableFloatStateOf(SampleTracking) }
    Slider(
      value = tracking,
      onValueChange = { tracking = it },
      contentDescription = stringResource(Res.string.gallery_slider_tracking),
    )
  }
}

@Composable
internal fun SegmentedSamples() {
  SampleGroup(Res.string.gallery_section_segmented) {
    var view by remember { mutableStateOf(ShelfView.Shelf) }
    SegmentedControl(
      value = view,
      onValueChange = { view = it },
      options = ShelfView.entries,
      label = { stringResource(it.label) },
    )
  }
}

@Composable
internal fun SwatchSamples() {
  SampleGroup(Res.string.gallery_section_swatches) {
    var sleeve by remember { mutableStateOf(SleeveColor.Teal) }
    SwatchPicker(
      value = sleeve,
      onValueChange = { sleeve = it },
      options = SleeveColor.entries,
      swatchColor = { it.fill },
      swatchDescription = { stringResource(it.label) },
      contentDescription = stringResource(Res.string.sleeve_color_picker),
    )
  }
}

@Composable
internal fun ProgressSamples() {
  SampleGroup(Res.string.gallery_section_progress) {
    ProgressBar(
      progress = SampleProgress,
      contentDescription = stringResource(Res.string.gallery_progress_copy),
    )
    SampleRow {
      Spinner(contentDescription = stringResource(Res.string.gallery_progress_loading))
      Button(Res.string.gallery_progress_loading, onClick = {}, loading = true)
      Button(
        Res.string.gallery_progress_loading,
        onClick = {},
        variant = ButtonVariant.Highlight,
        loading = true,
      )
    }
  }
}

@Composable
internal fun OverlaySamples() {
  SampleGroup(Res.string.gallery_section_overlays) {
    var sheetOpen by remember { mutableStateOf(false) }
    var panelOpen by remember { mutableStateOf(false) }
    val panelAnchor = rememberPanelAnchor()
    var dialogOpen by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    val snackbar = LocalSnackbarProvider.current
    val snackbarMessage = stringResource(Res.string.gallery_snackbar_message)
    val snackbarAction = stringResource(Res.string.gallery_snackbar_action)

    SampleRow {
      Button(
        Res.string.gallery_overlay_sheet,
        onClick = { sheetOpen = true },
        variant = ButtonVariant.Outline,
        size = ButtonSize.Small,
      )
      Button(
        Res.string.gallery_overlay_panel,
        onClick = { panelOpen = true },
        modifier = Modifier.panelAnchor(panelAnchor),
        variant = ButtonVariant.Outline,
        size = ButtonSize.Small,
      )
      Button(
        Res.string.gallery_overlay_dialog,
        onClick = { dialogOpen = true },
        variant = ButtonVariant.Outline,
        size = ButtonSize.Small,
      )
      DropdownMenu(
        expanded = menuOpen,
        onExpandedChange = { menuOpen = it },
        anchor = {
          Button(
            Res.string.gallery_overlay_menu,
            onClick = { menuOpen = !menuOpen },
            variant = ButtonVariant.Outline,
            size = ButtonSize.Small,
          )
        },
      ) {
        DropdownMenuItem(
          text = stringResource(Res.string.gallery_menu_rename),
          onClick = {},
          leadingIcon = Icons.Rename,
        )
        DropdownMenuItem(
          text = stringResource(Res.string.gallery_menu_fullscreen),
          onClick = {},
          leadingIcon = Icons.Fullscreen,
        )
        DropdownMenuItem(
          text = stringResource(Res.string.gallery_menu_eject),
          onClick = {},
          leadingIcon = Icons.Eject,
        )
      }
      Button(
        Res.string.gallery_overlay_snackbar,
        onClick = { snackbar.show(snackbarMessage, actionLabel = snackbarAction) },
        variant = ButtonVariant.Outline,
        size = ButtonSize.Small,
      )
    }

    Sheet(visible = sheetOpen, onDismiss = { sheetOpen = false }) {
      Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.md)) {
        Text(Res.string.gallery_sheet_title, style = Theme.typography.title)
        Text(Res.string.gallery_sheet_body, style = Theme.typography.bodyLarge)
        Button(
          Res.string.gallery_sheet_done,
          onClick = { sheetOpen = false },
          modifier = Modifier.padding(bottom = Theme.elevation.sm),
          fullWidth = true,
        )
      }
    }

    AnchoredPanel(visible = panelOpen, onDismiss = { panelOpen = false }, anchor = panelAnchor.bounds) {
      Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.md)) {
        Text(Res.string.gallery_sheet_title, style = Theme.typography.title)
        Text(Res.string.gallery_sheet_body, style = Theme.typography.bodyLarge)
        Button(
          Res.string.gallery_sheet_done,
          onClick = { panelOpen = false },
          modifier = Modifier.padding(bottom = Theme.elevation.sm),
          fullWidth = true,
        )
      }
    }

    Dialog(
      visible = dialogOpen,
      onDismiss = { dialogOpen = false },
      title = stringResource(Res.string.gallery_dialog_title),
      body = stringResource(Res.string.gallery_dialog_body),
    ) {
      Button(
        Res.string.gallery_dialog_keep,
        onClick = { dialogOpen = false },
        variant = ButtonVariant.Outline,
        size = ButtonSize.Small,
      )
      Button(
        Res.string.gallery_dialog_erase,
        onClick = { dialogOpen = false },
        variant = ButtonVariant.Danger,
        size = ButtonSize.Small,
      )
    }
  }
}

@Composable
internal fun StickerSamples() {
  SampleGroup(Res.string.gallery_section_stickers) {
    SampleRow {
      Sticker(stringResource(Res.string.gallery_sticker_kind))
      Sticker(
        stringResource(Res.string.gallery_sticker_pick),
        color = Theme.colors.primary,
        tiltDegrees = StickerTiltRight,
      )
    }
  }
}

@Composable
internal fun EmptyStateSample() {
  SampleGroup(Res.string.gallery_section_empty) {
    EmptyState(
      title = stringResource(Res.string.gallery_empty_title),
      body = stringResource(Res.string.gallery_empty_body),
      action = {
        Button(Res.string.gallery_button_add, onClick = {}, leadingIcon = Icons.Add)
      },
    )
  }
}
