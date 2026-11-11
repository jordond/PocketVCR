package app.bekindrewind.feature.gallery.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import app.bekindrewind.resources.Res
import app.bekindrewind.resources.gallery_cassette_label
import app.bekindrewind.resources.gallery_player_title
import app.bekindrewind.resources.gallery_section_sleeves
import app.bekindrewind.resources.gallery_section_transport_bar
import app.bekindrewind.resources.gallery_section_transport_compact
import app.bekindrewind.resources.gallery_section_transport_floating
import app.bekindrewind.resources.gallery_shelf_title
import app.bekindrewind.resources.gallery_sleeve_actions
import app.bekindrewind.resources.gallery_sleeve_dated_duration
import app.bekindrewind.resources.gallery_sleeve_dated_second
import app.bekindrewind.resources.gallery_sleeve_missing
import app.bekindrewind.resources.gallery_sleeve_missing_duration
import app.bekindrewind.resources.gallery_sleeve_missing_second
import app.bekindrewind.resources.gallery_sleeve_named
import app.bekindrewind.resources.gallery_sleeve_named_duration
import app.bekindrewind.resources.gallery_sleeve_named_second
import app.bekindrewind.resources.gallery_sleeve_opened
import app.bekindrewind.resources.gallery_sleeve_short
import app.bekindrewind.resources.gallery_sleeve_short_duration
import app.bekindrewind.resources.gallery_sleeve_short_second
import app.bekindrewind.resources.gallery_sleeve_sticker
import app.bekindrewind.resources.gallery_tag_new
import app.bekindrewind.resources.gallery_transport_held
import app.bekindrewind.resources.gallery_transport_pending
import app.bekindrewind.ui.components.TapeSleeve
import app.bekindrewind.ui.components.TransportBar
import app.bekindrewind.ui.components.TransportBarArrangement
import app.bekindrewind.ui.components.TransportButton
import app.bekindrewind.ui.kit.Ground
import app.bekindrewind.ui.kit.Switch
import app.bekindrewind.ui.kit.Tag
import app.bekindrewind.ui.kit.Text
import app.bekindrewind.ui.kit.snackbar.LocalSnackbarProvider
import app.bekindrewind.ui.theme.Ground
import app.bekindrewind.ui.theme.SleeveColor
import app.bekindrewind.ui.theme.Theme
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private const val HorizonFraction = 0.62f
private const val SunCentreX = 0.7f
private const val SunCentreY = 0.4f
private const val SunRadiusFraction = 0.22f
private const val SleeveColumns = 2

@Composable
internal fun AppComponentSamples() {
    Ground(Ground.Paper, modifier = Modifier.fillMaxWidth()) {
        SampleColumn {
            Text(Res.string.gallery_shelf_title, style = Theme.typography.screenTitle)
            SleeveSamples()
        }
    }
    Ground(Ground.Night, modifier = Modifier.fillMaxWidth()) {
        SampleColumn {
            Text(Res.string.gallery_player_title, style = Theme.typography.screenTitle)
            TransportSamples()
        }
    }
}

@Composable
private fun SampleColumn(content: @Composable () -> Unit) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = Theme.spacing.screenSide, vertical = Theme.spacing.xxl),
        verticalArrangement = Arrangement.spacedBy(Theme.spacing.xl),
    ) {
        content()
    }
}

private data class SampleTape(
    val name: StringResource,
    val secondLine: StringResource,
    val duration: StringResource,
    val sleeveColor: SleeveColor,
    val hasPicture: Boolean = true,
    val available: Boolean = true,
)

private val SampleTapes =
    listOf(
        SampleTape(
            name = Res.string.gallery_cassette_label,
            secondLine = Res.string.gallery_sleeve_dated_second,
            duration = Res.string.gallery_sleeve_dated_duration,
            sleeveColor = SleeveColor.Magenta,
        ),
        SampleTape(
            name = Res.string.gallery_sleeve_named,
            secondLine = Res.string.gallery_sleeve_named_second,
            duration = Res.string.gallery_sleeve_named_duration,
            sleeveColor = SleeveColor.Teal,
        ),
        SampleTape(
            name = Res.string.gallery_sleeve_short,
            secondLine = Res.string.gallery_sleeve_short_second,
            duration = Res.string.gallery_sleeve_short_duration,
            sleeveColor = SleeveColor.Yellow,
            hasPicture = false,
        ),
        SampleTape(
            name = Res.string.gallery_sleeve_missing,
            secondLine = Res.string.gallery_sleeve_missing_second,
            duration = Res.string.gallery_sleeve_missing_duration,
            sleeveColor = SleeveColor.InkSoft,
            available = false,
        ),
    )

@Composable
private fun SleeveSamples() {
    var stickerShown by remember { mutableStateOf(true) }
    val snackbar = LocalSnackbarProvider.current
    val opened = stringResource(Res.string.gallery_sleeve_opened)
    val actions = stringResource(Res.string.gallery_sleeve_actions)
    val sticker = stringResource(Res.string.gallery_tag_new)

    SampleGroup(Res.string.gallery_section_sleeves) {
        Column(
            modifier =
                Modifier
                    .widthIn(max = Theme.sizes.dialogMaxWidth)
                    .fillMaxWidth()
                    .padding(top = Theme.spacing.sm, end = Theme.spacing.sm),
            verticalArrangement = Arrangement.spacedBy(Theme.spacing.sleeveGap),
        ) {
            SampleTapes.chunked(SleeveColumns).forEachIndexed { rowIndex, row ->
                Row(horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sleeveGap)) {
                    row.forEachIndexed { columnIndex, tape ->
                        val first = rowIndex == 0 && columnIndex == 0
                        TapeSleeve(
                            name = stringResource(tape.name),
                            secondLine = stringResource(tape.secondLine),
                            duration = stringResource(tape.duration),
                            sleeveColor = tape.sleeveColor,
                            onClick = { snackbar.show(opened) },
                            modifier = Modifier.weight(1f),
                            available = tape.available,
                            sticker = sticker.takeIf { first && stickerShown },
                            onLongClick = { snackbar.show(actions) },
                            onMoreClick = { snackbar.show(actions) },
                            thumbnail = if (tape.hasPicture) ({ SamplePicture() }) else null,
                        )
                    }
                }
            }
        }
        LabelledControl(Res.string.gallery_sleeve_sticker) {
            Switch(checked = stickerShown, onCheckedChange = { stickerShown = it })
        }
    }
}

@Composable
private fun SamplePicture() {
    val sky = Theme.colors.secondary
    val sun = Theme.colors.highlight
    val land = Theme.colors.primary
    Box(Modifier.drawBehind { drawSampleScene(sky = sky, sun = sun, land = land) })
}

private fun DrawScope.drawSampleScene(
    sky: Color,
    sun: Color,
    land: Color,
) {
    drawRect(sky)
    drawCircle(
        color = sun,
        radius = size.minDimension * SunRadiusFraction,
        center = Offset(size.width * SunCentreX, size.height * SunCentreY),
    )
    val horizon = size.height * HorizonFraction
    drawRect(land, topLeft = Offset(0f, horizon), size = Size(size.width, size.height - horizon))
}

@Composable
private fun TransportSamples() {
    var active by remember { mutableStateOf<TransportButton?>(TransportButton.Play) }
    var pending by remember { mutableStateOf<TransportButton?>(null) }
    var deckBusy by remember { mutableStateOf(false) }
    var held by remember { mutableStateOf(false) }

    fun accept(button: TransportButton) {
        active = button.takeUnless { it == TransportButton.Stop }
    }

    val onCommand: (TransportButton) -> Unit = { button ->
        if (deckBusy) pending = button else accept(button)
    }
    val onHold: (TransportButton, Boolean) -> Unit = { _, isHeld -> held = isHeld }

    SampleGroup(Res.string.gallery_section_transport_bar) {
        TransportBar(
            onCommand = onCommand,
            modifier = Modifier.widthIn(max = Theme.sizes.dialogMaxWidth).fillMaxWidth(),
            active = active,
            pending = pending,
            onHold = onHold,
        )
        SampleRow {
            LabelledControl(Res.string.gallery_transport_pending) {
                Switch(
                    checked = deckBusy,
                    onCheckedChange = { busy ->
                        deckBusy = busy
                        if (!busy) {
                            pending?.let(::accept)
                            pending = null
                        }
                    },
                )
            }
            if (held) Tag(Res.string.gallery_transport_held)
        }
    }
    SampleGroup(Res.string.gallery_section_transport_compact) {
        TransportBar(
            onCommand = onCommand,
            arrangement = TransportBarArrangement.Compact,
            active = active,
            pending = pending,
            onHold = onHold,
        )
    }
    SampleGroup(Res.string.gallery_section_transport_floating) {
        Ground(Ground.Screen, modifier = Modifier.fillMaxWidth()) {
            TransportBar(
                onCommand = onCommand,
                modifier =
                    Modifier
                        .align(Alignment.Center)
                        .padding(vertical = Theme.spacing.xl)
                        .padding(end = Theme.elevation.sm, bottom = Theme.elevation.sm),
                arrangement = TransportBarArrangement.Floating,
                active = active,
                pending = pending,
                onHold = onHold,
            )
        }
    }
}
