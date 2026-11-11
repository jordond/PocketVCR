package app.bekindrewind.feature.gallery.ui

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
import app.bekindrewind.resources.Res
import app.bekindrewind.resources.gallery_button_add
import app.bekindrewind.resources.gallery_checkbox_stereo
import app.bekindrewind.resources.gallery_checkbox_tracking
import app.bekindrewind.resources.gallery_dialog_body
import app.bekindrewind.resources.gallery_dialog_erase
import app.bekindrewind.resources.gallery_dialog_keep
import app.bekindrewind.resources.gallery_dialog_title
import app.bekindrewind.resources.gallery_empty_body
import app.bekindrewind.resources.gallery_empty_title
import app.bekindrewind.resources.gallery_field_error
import app.bekindrewind.resources.gallery_field_error_label
import app.bekindrewind.resources.gallery_field_hand_label
import app.bekindrewind.resources.gallery_field_hand_value
import app.bekindrewind.resources.gallery_field_label
import app.bekindrewind.resources.gallery_field_placeholder
import app.bekindrewind.resources.gallery_menu_eject
import app.bekindrewind.resources.gallery_menu_fullscreen
import app.bekindrewind.resources.gallery_menu_rename
import app.bekindrewind.resources.gallery_overlay_dialog
import app.bekindrewind.resources.gallery_overlay_menu
import app.bekindrewind.resources.gallery_overlay_sheet
import app.bekindrewind.resources.gallery_overlay_snackbar
import app.bekindrewind.resources.gallery_progress_copy
import app.bekindrewind.resources.gallery_progress_loading
import app.bekindrewind.resources.gallery_radio_group
import app.bekindrewind.resources.gallery_section_empty
import app.bekindrewind.resources.gallery_section_fields
import app.bekindrewind.resources.gallery_section_overlays
import app.bekindrewind.resources.gallery_section_progress
import app.bekindrewind.resources.gallery_section_segmented
import app.bekindrewind.resources.gallery_section_slider
import app.bekindrewind.resources.gallery_section_stickers
import app.bekindrewind.resources.gallery_section_swatches
import app.bekindrewind.resources.gallery_section_toggles
import app.bekindrewind.resources.gallery_sheet_body
import app.bekindrewind.resources.gallery_sheet_done
import app.bekindrewind.resources.gallery_sheet_title
import app.bekindrewind.resources.gallery_slider_tracking
import app.bekindrewind.resources.gallery_snackbar_action
import app.bekindrewind.resources.gallery_snackbar_message
import app.bekindrewind.resources.gallery_speed_extended
import app.bekindrewind.resources.gallery_speed_long
import app.bekindrewind.resources.gallery_speed_standard
import app.bekindrewind.resources.gallery_sticker_kind
import app.bekindrewind.resources.gallery_sticker_pick
import app.bekindrewind.resources.gallery_switch_auto_play
import app.bekindrewind.resources.gallery_switch_auto_rewind
import app.bekindrewind.resources.gallery_view_grid
import app.bekindrewind.resources.gallery_view_recent
import app.bekindrewind.resources.gallery_view_shelf
import app.bekindrewind.resources.sleeve_color_ink
import app.bekindrewind.resources.sleeve_color_magenta
import app.bekindrewind.resources.sleeve_color_picker
import app.bekindrewind.resources.sleeve_color_teal
import app.bekindrewind.resources.sleeve_color_yellow
import app.bekindrewind.ui.icons.Icons
import app.bekindrewind.ui.kit.Button
import app.bekindrewind.ui.kit.ButtonSize
import app.bekindrewind.ui.kit.ButtonVariant
import app.bekindrewind.ui.kit.Checkbox
import app.bekindrewind.ui.kit.Dialog
import app.bekindrewind.ui.kit.DropdownMenu
import app.bekindrewind.ui.kit.DropdownMenuItem
import app.bekindrewind.ui.kit.EmptyState
import app.bekindrewind.ui.kit.ProgressBar
import app.bekindrewind.ui.kit.RadioGroup
import app.bekindrewind.ui.kit.SegmentedControl
import app.bekindrewind.ui.kit.Sheet
import app.bekindrewind.ui.kit.Slider
import app.bekindrewind.ui.kit.Spinner
import app.bekindrewind.ui.kit.Sticker
import app.bekindrewind.ui.kit.SwatchPicker
import app.bekindrewind.ui.kit.Switch
import app.bekindrewind.ui.kit.Text
import app.bekindrewind.ui.kit.TextField
import app.bekindrewind.ui.kit.TextFieldVariant
import app.bekindrewind.ui.kit.snackbar.LocalSnackbarProvider
import app.bekindrewind.ui.theme.SleeveColor
import app.bekindrewind.ui.theme.Theme
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private const val SampleProgress = 0.62f
private const val SampleTracking = 0.4f
private const val StickerTiltRight = 6f

private enum class TapeSpeed(val label: StringResource) {
    Standard(Res.string.gallery_speed_standard),
    Long(Res.string.gallery_speed_long),
    Extended(Res.string.gallery_speed_extended),
}

private enum class ShelfView(val label: StringResource) {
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
internal fun LabelledControl(label: StringResource, control: @Composable () -> Unit) {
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
