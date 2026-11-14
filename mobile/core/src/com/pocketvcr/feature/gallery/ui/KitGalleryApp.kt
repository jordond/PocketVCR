package com.pocketvcr.feature.gallery.ui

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
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.gallery_cassette_label
import com.pocketvcr.resources.gallery_player_title
import com.pocketvcr.resources.gallery_section_sleeves
import com.pocketvcr.resources.gallery_section_transport_bar
import com.pocketvcr.resources.gallery_shelf_title
import com.pocketvcr.resources.gallery_sleeve_actions
import com.pocketvcr.resources.gallery_sleeve_blank
import com.pocketvcr.resources.gallery_sleeve_blank_duration
import com.pocketvcr.resources.gallery_sleeve_blank_second
import com.pocketvcr.resources.gallery_sleeve_dated_duration
import com.pocketvcr.resources.gallery_sleeve_dated_second
import com.pocketvcr.resources.gallery_sleeve_ink
import com.pocketvcr.resources.gallery_sleeve_ink_duration
import com.pocketvcr.resources.gallery_sleeve_ink_second
import com.pocketvcr.resources.gallery_sleeve_long
import com.pocketvcr.resources.gallery_sleeve_long_duration
import com.pocketvcr.resources.gallery_sleeve_long_second
import com.pocketvcr.resources.gallery_sleeve_missing
import com.pocketvcr.resources.gallery_sleeve_missing_duration
import com.pocketvcr.resources.gallery_sleeve_missing_second
import com.pocketvcr.resources.gallery_sleeve_named
import com.pocketvcr.resources.gallery_sleeve_named_duration
import com.pocketvcr.resources.gallery_sleeve_named_second
import com.pocketvcr.resources.gallery_sleeve_new
import com.pocketvcr.resources.gallery_sleeve_new_duration
import com.pocketvcr.resources.gallery_sleeve_new_second
import com.pocketvcr.resources.gallery_sleeve_opened
import com.pocketvcr.resources.gallery_sleeve_short
import com.pocketvcr.resources.gallery_sleeve_short_duration
import com.pocketvcr.resources.gallery_sleeve_short_second
import com.pocketvcr.resources.gallery_sleeve_sticker
import com.pocketvcr.resources.gallery_tag_new
import com.pocketvcr.resources.gallery_transport_held
import com.pocketvcr.resources.gallery_transport_pending
import com.pocketvcr.ui.components.TapeSleeve
import com.pocketvcr.ui.components.TransportBar
import com.pocketvcr.ui.components.TransportButton
import com.pocketvcr.ui.kit.Ground
import com.pocketvcr.ui.kit.Switch
import com.pocketvcr.ui.kit.Tag
import com.pocketvcr.ui.kit.Text
import com.pocketvcr.ui.kit.snackbar.LocalSnackbarProvider
import com.pocketvcr.ui.theme.Ground
import com.pocketvcr.ui.theme.SleeveColor
import com.pocketvcr.ui.theme.Theme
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
  val new: Boolean = false,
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
    ),
    SampleTape(
      name = Res.string.gallery_sleeve_ink,
      secondLine = Res.string.gallery_sleeve_ink_second,
      duration = Res.string.gallery_sleeve_ink_duration,
      sleeveColor = SleeveColor.InkSoft,
    ),
    SampleTape(
      name = Res.string.gallery_sleeve_new,
      secondLine = Res.string.gallery_sleeve_new_second,
      duration = Res.string.gallery_sleeve_new_duration,
      sleeveColor = SleeveColor.Teal,
      new = true,
    ),
    SampleTape(
      name = Res.string.gallery_sleeve_missing,
      secondLine = Res.string.gallery_sleeve_missing_second,
      duration = Res.string.gallery_sleeve_missing_duration,
      sleeveColor = SleeveColor.Magenta,
      available = false,
    ),
    SampleTape(
      name = Res.string.gallery_sleeve_blank,
      secondLine = Res.string.gallery_sleeve_blank_second,
      duration = Res.string.gallery_sleeve_blank_duration,
      sleeveColor = SleeveColor.Magenta,
      hasPicture = false,
    ),
    SampleTape(
      name = Res.string.gallery_sleeve_long,
      secondLine = Res.string.gallery_sleeve_long_second,
      duration = Res.string.gallery_sleeve_long_duration,
      sleeveColor = SleeveColor.InkSoft,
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
      SampleTapes.chunked(SleeveColumns).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sleeveGap)) {
          row.forEach { tape ->
            TapeSleeve(
              name = stringResource(tape.name),
              secondLine = stringResource(tape.secondLine),
              duration = stringResource(tape.duration),
              sleeveColor = tape.sleeveColor,
              onClick = { snackbar.show(opened) },
              modifier = Modifier.weight(1f),
              available = tape.available,
              sticker = sticker.takeIf { tape.new && stickerShown },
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

/** A stand-in for the deck behind the transport samples: it accepts a key at once, or holds it while busy. */
internal class SampleTransport {
  var active by mutableStateOf<TransportButton?>(TransportButton.PlayPause)
    private set
  var pending by mutableStateOf<TransportButton?>(null)
    private set
  var playing by mutableStateOf(true)
    private set
  var busy by mutableStateOf(false)
    private set
  var held by mutableStateOf(false)
    private set

  fun press(button: TransportButton) {
    if (busy) pending = button else accept(button)
  }

  fun hold(isHeld: Boolean) {
    held = isHeld
  }

  fun occupy(isBusy: Boolean) {
    busy = isBusy
    if (isBusy) return
    pending?.let(::accept)
    pending = null
  }

  private fun accept(button: TransportButton) {
    playing = button == TransportButton.PlayPause && !(active == button && playing)
    active = button
  }
}

@Composable
internal fun TransportControls(transport: SampleTransport) {
  SampleRow {
    LabelledControl(Res.string.gallery_transport_pending) {
      Switch(checked = transport.busy, onCheckedChange = transport::occupy)
    }
    if (transport.held) Tag(Res.string.gallery_transport_held)
  }
}

@Composable
private fun TransportSamples() {
  val transport = remember { SampleTransport() }

  SampleGroup(Res.string.gallery_section_transport_bar) {
    Ground(Ground.Screen, modifier = Modifier.fillMaxWidth()) {
      TransportBar(
        onCommand = transport::press,
        modifier =
          Modifier
            .align(Alignment.Center)
            .padding(vertical = Theme.spacing.xl)
            .padding(end = Theme.elevation.sm, bottom = Theme.elevation.sm),
        active = transport.active,
        pending = transport.pending,
        playing = transport.playing,
        onHold = { _, held -> transport.hold(held) },
      )
    }
    TransportControls(transport)
  }
}
