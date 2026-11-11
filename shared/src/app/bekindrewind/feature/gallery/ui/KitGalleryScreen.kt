package app.bekindrewind.feature.gallery.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.bekindrewind.resources.Res
import app.bekindrewind.resources.action_add
import app.bekindrewind.resources.action_eject
import app.bekindrewind.resources.action_exit_fullscreen
import app.bekindrewind.resources.action_fast_forward
import app.bekindrewind.resources.action_fullscreen
import app.bekindrewind.resources.action_pause
import app.bekindrewind.resources.action_play
import app.bekindrewind.resources.action_rename
import app.bekindrewind.resources.action_rewind
import app.bekindrewind.resources.action_stop
import app.bekindrewind.resources.gallery_button_add
import app.bekindrewind.resources.gallery_button_danger
import app.bekindrewind.resources.gallery_button_disabled
import app.bekindrewind.resources.gallery_button_highlight
import app.bekindrewind.resources.gallery_button_large
import app.bekindrewind.resources.gallery_button_medium
import app.bekindrewind.resources.gallery_button_outline
import app.bekindrewind.resources.gallery_button_primary
import app.bekindrewind.resources.gallery_button_small
import app.bekindrewind.resources.gallery_night_title
import app.bekindrewind.resources.gallery_paper_title
import app.bekindrewind.resources.gallery_section_buttons
import app.bekindrewind.resources.gallery_section_tags
import app.bekindrewind.resources.gallery_section_transport
import app.bekindrewind.resources.gallery_section_type
import app.bekindrewind.resources.gallery_tag_missing
import app.bekindrewind.resources.gallery_tag_new
import app.bekindrewind.resources.gallery_tag_rewound
import app.bekindrewind.resources.gallery_tag_staff_pick
import app.bekindrewind.resources.gallery_type_body
import app.bekindrewind.resources.gallery_type_body_large
import app.bekindrewind.resources.gallery_type_button
import app.bekindrewind.resources.gallery_type_button_small
import app.bekindrewind.resources.gallery_type_caption
import app.bekindrewind.resources.gallery_type_card_title
import app.bekindrewind.resources.gallery_type_display
import app.bekindrewind.resources.gallery_type_hand
import app.bekindrewind.resources.gallery_type_label
import app.bekindrewind.resources.gallery_type_osd
import app.bekindrewind.resources.gallery_type_readout
import app.bekindrewind.resources.gallery_type_screen_title
import app.bekindrewind.resources.gallery_type_tag
import app.bekindrewind.resources.gallery_type_title
import app.bekindrewind.ui.icons.Icons
import app.bekindrewind.ui.kit.Button
import app.bekindrewind.ui.kit.ButtonSize
import app.bekindrewind.ui.kit.ButtonVariant
import app.bekindrewind.ui.kit.Ground
import app.bekindrewind.ui.kit.IconButton
import app.bekindrewind.ui.kit.RoundButton
import app.bekindrewind.ui.kit.Separator
import app.bekindrewind.ui.kit.Tag
import app.bekindrewind.ui.kit.Text
import app.bekindrewind.ui.kit.snackbar.SnackbarProvider
import app.bekindrewind.ui.theme.Ground
import app.bekindrewind.ui.theme.Theme
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private const val TagTiltLeft = -3f
private const val TagTiltRight = 2f

@Composable
internal fun KitGalleryScreen(modifier: Modifier = Modifier) {
    SnackbarProvider(modifier = modifier.fillMaxSize()) {
        Ground(Ground.Paper, modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()).safeDrawingPadding()) {
                HardwareSamples()
                AppComponentSamples()
                GallerySection(Res.string.gallery_paper_title)
                Ground(Ground.Night, modifier = Modifier.fillMaxWidth()) {
                    GallerySection(Res.string.gallery_night_title)
                }
            }
        }
    }
}

@Composable
private fun GallerySection(title: StringResource) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = Theme.spacing.screenSide, vertical = Theme.spacing.xxl),
        verticalArrangement = Arrangement.spacedBy(Theme.spacing.xl),
    ) {
        Text(title, style = Theme.typography.screenTitle)
        TypeSamples()
        ButtonSamples()
        TransportSamples()
        TagSamples()
        FieldSamples()
        ToggleSamples()
        SliderSamples()
        SegmentedSamples()
        SwatchSamples()
        ProgressSamples()
        OverlaySamples()
        StickerSamples()
        Separator()
        EmptyStateSample()
    }
}

@Composable
internal fun SampleGroup(title: StringResource, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm)) {
        Text(title, color = Theme.colors.primaryText, style = Theme.typography.cardTitle)
        content()
    }
}

@Composable
private fun TypeSamples() {
    SampleGroup(Res.string.gallery_section_type) {
        val type = Theme.typography
        Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs)) {
            Text(Res.string.gallery_type_display, style = type.display)
            Text(Res.string.gallery_type_screen_title, style = type.screenTitle)
            Text(Res.string.gallery_type_title, style = type.title)
            Text(Res.string.gallery_type_button, style = type.button)
            Text(Res.string.gallery_type_button_small, style = type.buttonSmall)
            Text(Res.string.gallery_type_card_title, style = type.cardTitle)
            Text(Res.string.gallery_type_tag, style = type.tag)
            Text(Res.string.gallery_type_body_large, style = type.bodyLarge)
            Text(Res.string.gallery_type_body, style = type.body)
            Text(Res.string.gallery_type_label, style = type.label)
            Text(
                Res.string.gallery_type_caption,
                color = Theme.colors.contentMuted,
                style = type.caption,
            )
            Text(Res.string.gallery_type_hand, style = type.hand)
            Text(Res.string.gallery_type_osd, style = type.osd)
            Text(Res.string.gallery_type_readout, style = type.readout)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SampleRow(content: @Composable () -> Unit) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(Theme.spacing.md),
        verticalArrangement = Arrangement.spacedBy(Theme.spacing.md),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        content()
    }
}

@Composable
private fun ButtonSamples() {
    SampleGroup(Res.string.gallery_section_buttons) {
        SampleRow {
            Button(Res.string.gallery_button_primary, onClick = {}, leadingIcon = Icons.Play)
            Button(
                Res.string.gallery_button_highlight,
                onClick = {},
                variant = ButtonVariant.Highlight,
            )
            Button(
                Res.string.gallery_button_outline,
                onClick = {},
                variant = ButtonVariant.Outline,
                leadingIcon = Icons.Rename,
            )
            Button(Res.string.gallery_button_danger, onClick = {}, variant = ButtonVariant.Danger)
            Button(Res.string.gallery_button_disabled, onClick = {}, enabled = false)
        }
        SampleRow {
            Button(Res.string.gallery_button_small, onClick = {}, size = ButtonSize.Small)
            Button(Res.string.gallery_button_medium, onClick = {}, size = ButtonSize.Medium)
            Button(Res.string.gallery_button_large, onClick = {}, size = ButtonSize.Large)
        }
        Button(
            Res.string.gallery_button_add,
            onClick = {},
            size = ButtonSize.Large,
            fullWidth = true,
            leadingIcon = Icons.Add,
        )
    }
}

@Composable
private fun TransportSamples() {
    SampleGroup(Res.string.gallery_section_transport) {
        SampleRow {
            RoundButton(
                icon = Icons.Rewind,
                contentDescription = stringResource(Res.string.action_rewind),
                onClick = {},
                fill = Theme.colors.secondary,
            )
            RoundButton(
                icon = Icons.Stop,
                contentDescription = stringResource(Res.string.action_stop),
                onClick = {},
            )
            RoundButton(
                icon = Icons.Play,
                contentDescription = stringResource(Res.string.action_play),
                onClick = {},
                fill = Theme.colors.highlight,
                size = Theme.sizes.transportPlay,
                iconSize = Theme.sizes.iconLarge,
            )
            RoundButton(
                icon = Icons.Pause,
                contentDescription = stringResource(Res.string.action_pause),
                onClick = {},
            )
            RoundButton(
                icon = Icons.FastForward,
                contentDescription = stringResource(Res.string.action_fast_forward),
                onClick = {},
                fill = Theme.colors.secondary,
            )
            RoundButton(
                icon = Icons.Eject,
                contentDescription = stringResource(Res.string.action_eject),
                onClick = {},
                fill = Theme.colors.primary,
            )
        }
        SampleRow {
            IconButton(
                icon = Icons.Add,
                contentDescription = stringResource(Res.string.action_add),
                onClick = {},
            )
            IconButton(
                icon = Icons.Rename,
                contentDescription = stringResource(Res.string.action_rename),
                onClick = {},
            )
            IconButton(
                icon = Icons.Fullscreen,
                contentDescription = stringResource(Res.string.action_fullscreen),
                onClick = {},
            )
            IconButton(
                icon = Icons.ExitFullscreen,
                contentDescription = stringResource(Res.string.action_exit_fullscreen),
                onClick = {},
            )
        }
    }
}

@Composable
private fun TagSamples() {
    SampleGroup(Res.string.gallery_section_tags) {
        SampleRow {
            Tag(Res.string.gallery_tag_new, tiltDegrees = TagTiltLeft)
            Tag(Res.string.gallery_tag_rewound, color = Theme.colors.surface)
            Tag(
                Res.string.gallery_tag_staff_pick,
                color = Theme.colors.primary,
                tiltDegrees = TagTiltRight,
            )
            Tag(Res.string.gallery_tag_missing, color = Theme.colors.secondary)
        }
    }
}
