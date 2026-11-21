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
import com.pocketvcr.resources.gallery_deck_lid
import com.pocketvcr.resources.gallery_deck_loaded
import com.pocketvcr.resources.gallery_deck_readout_counter
import com.pocketvcr.resources.gallery_deck_readout_empty
import com.pocketvcr.resources.gallery_deck_status
import com.pocketvcr.resources.gallery_hardware_title
import com.pocketvcr.resources.gallery_osd_play
import com.pocketvcr.resources.gallery_osd_speed
import com.pocketvcr.resources.gallery_remote_tape_of_one
import com.pocketvcr.resources.gallery_section_cassette
import com.pocketvcr.resources.gallery_section_deck
import com.pocketvcr.resources.gallery_section_deck_keys
import com.pocketvcr.resources.gallery_section_hardware_key
import com.pocketvcr.resources.gallery_section_remote
import com.pocketvcr.resources.gallery_section_television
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
import com.pocketvcr.ui.components.OsdOverlay
import com.pocketvcr.ui.components.Remote
import com.pocketvcr.ui.components.RemoteControls
import com.pocketvcr.ui.components.Television
import com.pocketvcr.ui.icons.Icons
import com.pocketvcr.ui.kit.Ground
import com.pocketvcr.ui.kit.IconButton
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
private const val SampleWear = 0.7f
private const val SampleVideos = 3
private const val FullWindMillis = 6000
private const val TapeMidpoint = 0.5f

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
    }
  }
  Ground(Ground.Night, modifier = Modifier.fillMaxWidth()) {
    HardwareColumn {
      DeckSamples(label = label, sleeve = sleeve, played = { played.value })
      HardwareKeySamples()
      RemoteSamples()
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
) {
  var loaded by remember { mutableStateOf(true) }
  var lidShut by remember { mutableStateOf(true) }
  val lid by animateFloatAsState(if (lidShut) 1f else 0f, Motion.Clunk, label = "DeckLid")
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
  val tape = if (loaded) DeckTape(label, sleeve, played = played) else null

  SampleGroup(Res.string.gallery_section_deck) {
    Deck(readout = readout, modifier = width, tape = tape, lid = { lid }, clockUnset = !loaded)
    SampleRow {
      LabelledControl(Res.string.gallery_deck_loaded) {
        Switch(checked = loaded, onCheckedChange = { loaded = it })
      }
      LabelledControl(Res.string.gallery_deck_lid) {
        Switch(checked = lidShut, onCheckedChange = { lidShut = it })
      }
    }
  }
  SampleGroup(Res.string.gallery_section_deck_keys) {
    Deck(
      readout = readout,
      modifier = width,
      tape = tape,
      lid = { lid },
      status = stringResource(Res.string.gallery_deck_status).takeIf { loaded },
      keys = keys,
      clockUnset = !loaded,
    )
    TransportControls(transport)
  }
}

@Composable
private fun HardwareKeySamples() {
  val key = Modifier.size(Theme.sizes.remoteStepKey, Theme.sizes.deckKeyRow + Theme.elevation.sm)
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
      HardwareKey(
        icon = Icons.Play,
        contentDescription = stringResource(Res.string.action_play),
        label = stringResource(Res.string.action_play),
        onClick = {},
        modifier = key,
      )
      HardwareKey(
        icon = Icons.Play,
        contentDescription = stringResource(Res.string.action_play),
        label = stringResource(Res.string.action_play),
        onClick = {},
        modifier = key,
        dead = true,
      )
    }
  }
}

@Composable
private fun RemoteSamples() {
  var tracking by remember { mutableStateOf(0f) }
  var wear by remember { mutableStateOf(SampleWear) }
  var speed by remember { mutableStateOf(TapeSpeed.SP) }
  var several by remember { mutableStateOf(true) }
  var video by remember { mutableStateOf(1) }
  SampleGroup(Res.string.gallery_section_remote) {
    Remote(
      controls =
        RemoteControls(
          tracking = tracking,
          wear = wear,
          tapeSpeed = speed,
          onTracking = { tracking = it },
          onWear = { wear = it },
          onTapeSpeed = { speed = it },
          onReset = {
            tracking = 0f
            wear = SampleWear
            speed = TapeSpeed.SP
          },
          onIndexBack = { video = (video - 1).coerceAtLeast(1) },
          onIndexForward = { video = (video + 1).coerceAtMost(SampleVideos) },
          indexNumber = video,
          indexLive = several,
        ),
      modifier = Modifier.fillMaxWidth(),
    )
    SampleRow {
      LabelledControl(Res.string.gallery_remote_tape_of_one) {
        Switch(checked = !several, onCheckedChange = { several = !it })
      }
    }
  }
}

@Composable
private fun TelevisionSamples() {
  var on by remember { mutableStateOf(true) }

  SampleGroup(Res.string.gallery_section_television) {
    SampleTelevision(
      on = on,
      modifier =
        Modifier
          .widthIn(max = Theme.sizes.dialogMaxWidth)
          .fillMaxWidth()
          .padding(end = Theme.elevation.lg),
    )
    SampleRow {
      LabelledControl(Res.string.gallery_television_power) {
        Switch(checked = on, onCheckedChange = { on = it })
      }
    }
  }
}

@Composable
private fun SampleTelevision(
  on: Boolean,
  modifier: Modifier = Modifier,
) {
  Television(
    modifier = modifier,
    on = on,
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
