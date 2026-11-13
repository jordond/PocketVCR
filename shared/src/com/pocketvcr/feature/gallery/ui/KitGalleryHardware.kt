package com.pocketvcr.feature.gallery.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.pocketvcr.core.domain.look.TapeSpeed
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.action_eject
import com.pocketvcr.resources.action_fullscreen
import com.pocketvcr.resources.action_play
import com.pocketvcr.resources.gallery_cassette_label
import com.pocketvcr.resources.gallery_cassette_played
import com.pocketvcr.resources.gallery_cassette_winding
import com.pocketvcr.resources.gallery_deck_flap
import com.pocketvcr.resources.gallery_deck_loaded
import com.pocketvcr.resources.gallery_deck_readout_counter
import com.pocketvcr.resources.gallery_deck_readout_empty
import com.pocketvcr.resources.gallery_deck_status
import com.pocketvcr.resources.gallery_hardware_title
import com.pocketvcr.resources.gallery_osd_play
import com.pocketvcr.resources.gallery_osd_speed
import com.pocketvcr.resources.gallery_section_cassette
import com.pocketvcr.resources.gallery_section_deck
import com.pocketvcr.resources.gallery_section_deck_keys
import com.pocketvcr.resources.gallery_section_hardware_key
import com.pocketvcr.resources.gallery_section_knob
import com.pocketvcr.resources.gallery_section_television
import com.pocketvcr.resources.gallery_television_controls
import com.pocketvcr.resources.gallery_television_landscape
import com.pocketvcr.resources.gallery_television_portrait
import com.pocketvcr.resources.gallery_television_power
import com.pocketvcr.resources.sleeve_color_picker
import com.pocketvcr.ui.components.BlueScreen
import com.pocketvcr.ui.components.Cassette
import com.pocketvcr.ui.components.CassetteView
import com.pocketvcr.ui.components.Deck
import com.pocketvcr.ui.components.DeckKeys
import com.pocketvcr.ui.components.DeckTape
import com.pocketvcr.ui.components.HardwareKey
import com.pocketvcr.ui.components.KeyLight
import com.pocketvcr.ui.components.Knob
import com.pocketvcr.ui.components.OsdOverlay
import com.pocketvcr.ui.components.Television
import com.pocketvcr.ui.components.TelevisionArrangement
import com.pocketvcr.ui.components.TelevisionControls
import com.pocketvcr.ui.icons.Icons
import com.pocketvcr.ui.kit.Ground
import com.pocketvcr.ui.kit.IconButton
import com.pocketvcr.ui.kit.SegmentedControl
import com.pocketvcr.ui.kit.Slider
import com.pocketvcr.ui.kit.SwatchPicker
import com.pocketvcr.ui.kit.Switch
import com.pocketvcr.ui.kit.Text
import com.pocketvcr.ui.theme.Ground
import com.pocketvcr.ui.theme.Motion
import com.pocketvcr.ui.theme.SleeveColor
import com.pocketvcr.ui.theme.Theme
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private const val SamplePlayed = 0.35f
private const val FullWindMillis = 6000
private const val TapeMidpoint = 0.5f
private const val LandscapeSampleAspectRatio = 1.5f

private val TelevisionArrangement.label: StringResource
  get() =
    when (this) {
      TelevisionArrangement.Portrait -> Res.string.gallery_television_portrait
      TelevisionArrangement.Landscape -> Res.string.gallery_television_landscape
    }

@Composable
internal fun HardwareSamples() {
  var sleeve by remember { mutableStateOf(SleeveColor.Magenta) }
  val played = remember { Animatable(SamplePlayed) }
  var winding by remember { mutableStateOf(false) }

  LaunchedEffect(winding) {
    if (winding) {
      val target = if (played.value < TapeMidpoint) 1f else 0f
      played.animateTo(target, tween(FullWindMillis, easing = LinearEasing))
      winding = false
    }
  }
  val label = stringResource(Res.string.gallery_cassette_label)

  Ground(Ground.Takeover, modifier = Modifier.fillMaxWidth()) {
    HardwareColumn {
      Text(Res.string.gallery_hardware_title, style = Theme.typography.screenTitle)
      CassetteSamples(
        label = label,
        sleeve = sleeve,
        onSleeveChange = { sleeve = it },
        played = played,
        winding = winding,
        onWindingChange = { winding = it },
      )
      KnobSamples()
    }
  }
  Ground(Ground.Night, modifier = Modifier.fillMaxWidth()) {
    HardwareColumn {
      DeckSamples(label = label, sleeve = sleeve, played = { played.value }, winding = winding)
      HardwareKeySamples()
      TelevisionSamples()
    }
  }
}

@Composable
private fun HardwareColumn(content: @Composable () -> Unit) {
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

@Composable
private fun CassetteSamples(
  label: String,
  sleeve: SleeveColor,
  onSleeveChange: (SleeveColor) -> Unit,
  played: Animatable<Float, AnimationVector1D>,
  winding: Boolean,
  onWindingChange: (Boolean) -> Unit,
) {
  val scope = rememberCoroutineScope()

  SampleGroup(Res.string.gallery_section_cassette) {
    val width = Modifier.widthIn(max = Theme.sizes.dialogMaxWidth).fillMaxWidth()
    Cassette(
      label = label,
      sleeveColor = sleeve,
      modifier = width.padding(end = Theme.elevation.lg, bottom = Theme.elevation.lg),
      played = { played.value },
      winding = winding,
      elevation = Theme.elevation.lg,
    )
    Cassette(
      label = label,
      sleeveColor = sleeve,
      modifier = width,
      view = CassetteView.Spine,
    )
    Slider(
      value = played.value,
      onValueChange = { scope.launch { played.snapTo(it) } },
      enabled = !winding,
      contentDescription = stringResource(Res.string.gallery_cassette_played),
    )
    SampleRow {
      LabelledControl(Res.string.gallery_cassette_winding) {
        Switch(checked = winding, onCheckedChange = onWindingChange)
      }
      SwatchPicker(
        value = sleeve,
        onValueChange = onSleeveChange,
        options = SleeveColor.entries,
        swatchColor = { it.fill },
        swatchDescription = { stringResource(it.label) },
        contentDescription = stringResource(Res.string.sleeve_color_picker),
      )
    }
  }
}

@Composable
private fun DeckSamples(
  label: String,
  sleeve: SleeveColor,
  played: () -> Float,
  winding: Boolean,
) {
  var loaded by remember { mutableStateOf(true) }
  var flapShut by remember { mutableStateOf(false) }
  val flap by animateFloatAsState(if (flapShut) 1f else 0f, Motion.Clunk, label = "DeckFlap")
  val transport = remember { SampleTransport() }
  val keys =
    DeckKeys(
      onCommand = transport::press,
      onEject = { loaded = false },
      active = transport.active.takeIf { loaded },
      pending = transport.pending,
      playing = transport.playing,
      enabled = loaded,
      onHold = { _, held -> transport.hold(held) },
    )
  val width = Modifier.widthIn(max = Theme.sizes.snackbarMaxWidth).fillMaxWidth()
  val readout =
    stringResource(
      if (loaded) Res.string.gallery_deck_readout_counter else Res.string.gallery_deck_readout_empty,
    )
  val tape = if (loaded) DeckTape(label, sleeve, played = played, winding = winding) else null

  SampleGroup(Res.string.gallery_section_deck) {
    Deck(readout = readout, modifier = width, tape = tape, flap = { flap })
    SampleRow {
      LabelledControl(Res.string.gallery_deck_loaded) {
        Switch(checked = loaded, onCheckedChange = { loaded = it })
      }
      LabelledControl(Res.string.gallery_deck_flap) {
        Switch(checked = flapShut, onCheckedChange = { flapShut = it })
      }
    }
  }
  SampleGroup(Res.string.gallery_section_deck_keys) {
    Deck(
      readout = readout,
      modifier = width,
      tape = tape,
      flap = { flap },
      status = stringResource(Res.string.gallery_deck_status).takeIf { loaded },
      keys = keys,
    )
    TransportControls(transport)
  }
}

@Composable
private fun HardwareKeySamples() {
  val key = Modifier.size(Theme.sizes.deckEjectKey, Theme.sizes.deckKeys)
  SampleGroup(Res.string.gallery_section_hardware_key) {
    SampleRow {
      KeyLight.entries.forEach { light ->
        HardwareKey(
          icon = Icons.Play,
          contentDescription = stringResource(Res.string.action_play),
          onClick = {},
          modifier = key,
          light = light,
          latched = light != KeyLight.Off,
        )
      }
      HardwareKey(
        icon = Icons.Eject,
        contentDescription = stringResource(Res.string.action_eject),
        onClick = {},
        modifier = key,
        enabled = false,
      )
    }
  }
}

@Composable
private fun KnobSamples() {
  var value by remember { mutableStateOf(SamplePlayed) }
  SampleGroup(Res.string.gallery_section_knob) {
    Knob(
      value = value,
      onValueChange = { value = it },
      contentDescription = stringResource(Res.string.gallery_section_knob),
    )
  }
}

@Composable
private fun TelevisionSamples() {
  var on by remember { mutableStateOf(true) }
  var arrangement by remember { mutableStateOf(TelevisionArrangement.Portrait) }
  var working by remember { mutableStateOf(true) }
  var tracking by remember { mutableStateOf(0f) }
  var wear by remember { mutableStateOf(SamplePlayed) }
  var speed by remember { mutableStateOf(TapeSpeed.SP) }
  val controls =
    TelevisionControls(
      tracking = tracking,
      wear = wear,
      tapeSpeed = speed,
      onTracking = { tracking = it },
      onWear = { wear = it },
      onTapeSpeed = { speed = it },
      enabled = on,
    ).takeIf { working }

  SampleGroup(Res.string.gallery_section_television) {
    val width = Modifier.widthIn(max = Theme.sizes.dialogMaxWidth).fillMaxWidth()
    when (arrangement) {
      TelevisionArrangement.Portrait -> {
        SampleTelevision(on = on, arrangement = arrangement, controls = controls, modifier = width)
      }
      TelevisionArrangement.Landscape -> {
        Box(width.aspectRatio(LandscapeSampleAspectRatio)) {
          SampleTelevision(
            on = on,
            arrangement = arrangement,
            controls = controls,
            modifier = Modifier.fillMaxHeight(),
          )
        }
      }
    }
    SampleRow {
      LabelledControl(Res.string.gallery_television_power) {
        Switch(checked = on, onCheckedChange = { on = it })
      }
      LabelledControl(Res.string.gallery_television_controls) {
        Switch(checked = working, onCheckedChange = { working = it })
      }
    }
    SegmentedControl(
      value = arrangement,
      onValueChange = { arrangement = it },
      options = TelevisionArrangement.entries,
      label = { stringResource(it.label) },
    )
  }
}

@Composable
private fun SampleTelevision(
  on: Boolean,
  arrangement: TelevisionArrangement,
  controls: TelevisionControls?,
  modifier: Modifier = Modifier,
) {
  Television(
    modifier = modifier,
    arrangement = arrangement,
    on = on,
    controls = controls,
    overlay = {
      IconButton(
        icon = Icons.Fullscreen,
        contentDescription = stringResource(Res.string.action_fullscreen),
        onClick = {},
        modifier = Modifier.align(Alignment.BottomEnd).padding(Theme.spacing.xs),
      )
    },
  ) {
    BlueScreen(Modifier.fillMaxSize())
    OsdOverlay(
      modifier = Modifier.fillMaxSize(),
      topLeft = stringResource(Res.string.gallery_osd_play),
      topRight = stringResource(Res.string.gallery_osd_speed),
      bottomLeft = stringResource(Res.string.gallery_deck_readout_counter),
    )
  }
}
