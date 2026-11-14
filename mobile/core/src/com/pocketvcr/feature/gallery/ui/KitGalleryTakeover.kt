package com.pocketvcr.feature.gallery.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.LayoutDirection
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.gallery_cassette_label
import com.pocketvcr.resources.gallery_deck_readout_counter
import com.pocketvcr.resources.gallery_section_takeover
import com.pocketvcr.resources.gallery_takeover_converting
import com.pocketvcr.resources.gallery_takeover_from_shelf
import com.pocketvcr.resources.gallery_takeover_play
import com.pocketvcr.resources.gallery_takeover_progress
import com.pocketvcr.resources.gallery_takeover_reduced
import com.pocketvcr.resources.gallery_takeover_seating
import com.pocketvcr.resources.gallery_takeover_stage
import com.pocketvcr.resources.gallery_takeover_threading
import com.pocketvcr.resources.gallery_takeover_unseating
import com.pocketvcr.resources.gallery_takeover_unthreading
import com.pocketvcr.ui.components.BlueScreen
import com.pocketvcr.ui.components.Deck
import com.pocketvcr.ui.components.DeckTape
import com.pocketvcr.ui.components.Television
import com.pocketvcr.ui.components.takeover.Mechanism
import com.pocketvcr.ui.components.takeover.TakeoverStage
import com.pocketvcr.ui.components.takeover.TakeoverTape
import com.pocketvcr.ui.components.takeover.TapeTakeover
import com.pocketvcr.ui.kit.Button
import com.pocketvcr.ui.kit.Ground
import com.pocketvcr.ui.kit.RadioGroup
import com.pocketvcr.ui.kit.Slider
import com.pocketvcr.ui.kit.Switch
import com.pocketvcr.ui.ktx.rememberPhaseProgress
import com.pocketvcr.ui.theme.Ground
import com.pocketvcr.ui.theme.SleeveColor
import com.pocketvcr.ui.theme.Theme
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private const val PhoneAspectRatio = 0.5f
private const val PictureWidth = 320
private const val PictureHeight = 240
private const val SunRadius = 0.2f
private const val SunX = 0.7f
private const val SunY = 0.3f
private const val HorizonY = 0.65f

private val TakeoverStage.label: StringResource
  get() =
    when (this) {
      TakeoverStage.Converting -> Res.string.gallery_takeover_converting
      TakeoverStage.Seating -> Res.string.gallery_takeover_seating
      TakeoverStage.Threading -> Res.string.gallery_takeover_threading
      TakeoverStage.Unthreading -> Res.string.gallery_takeover_unthreading
      TakeoverStage.Unseating -> Res.string.gallery_takeover_unseating
    }

@Composable
internal fun TakeoverSamples() {
  var stage by remember { mutableStateOf(TakeoverStage.Converting) }
  var scrub by remember { mutableFloatStateOf(0f) }
  var playing by remember { mutableStateOf(false) }
  var reduced by remember { mutableStateOf(false) }
  var fromShelf by remember { mutableStateOf(false) }
  var deckBounds by remember { mutableStateOf<Rect?>(null) }
  val played = rememberPhaseProgress(key = stage to playing, length = stage.length)
  val label = stringResource(Res.string.gallery_cassette_label)
  val picture = rememberSamplePicture()

  LaunchedEffect(playing, stage) {
    if (playing) {
      delay(stage.length)
      val next = stage.following
      if (next == null) playing = false else stage = next
    }
  }

  Ground(Ground.Night, modifier = Modifier.fillMaxWidth()) {
    Column(
      modifier =
        Modifier
          .fillMaxWidth()
          .padding(horizontal = Theme.spacing.screenSide, vertical = Theme.spacing.xxl),
      verticalArrangement = Arrangement.spacedBy(Theme.spacing.xl),
    ) {
      SampleGroup(Res.string.gallery_section_takeover) {
        Box(
          Modifier
            .widthIn(max = Theme.sizes.dialogMaxWidth)
            .fillMaxWidth()
            .aspectRatio(PhoneAspectRatio)
            .border(Theme.borders.regular, Theme.colors.outline, Theme.shapes.md)
            .clipToBounds(),
        ) {
          val progress = if (playing) played else ({ scrub })
          StandInPlayer(
            label = label,
            televisionRaise = { Mechanism.televisionRaise(stage, progress(), reduced) },
            onDeckBounds = { deckBounds = it },
          )
          TapeTakeover(
            stage = stage,
            progress = progress,
            tape = TakeoverTape(label = label, sleeveColor = SleeveColor.Magenta, picture = picture),
            origin = null,
            deckBounds = { deckBounds },
            reducedMotion = reduced,
            afterConversion = !fromShelf,
            onSkip = { playing = false },
          )
        }
        RadioGroup(
          value = stage,
          onValueChange = {
            stage = it
            playing = false
          },
          options = TakeoverStage.entries,
          contentDescription = stringResource(Res.string.gallery_takeover_stage),
          label = { stringResource(it.label) },
        )
        Slider(
          value = scrub,
          onValueChange = { scrub = it },
          enabled = !playing,
          contentDescription = stringResource(Res.string.gallery_takeover_progress),
        )
        SampleRow {
          LabelledControl(Res.string.gallery_takeover_reduced) {
            Switch(checked = reduced, onCheckedChange = { reduced = it })
          }
          LabelledControl(Res.string.gallery_takeover_from_shelf) {
            Switch(checked = fromShelf, onCheckedChange = { fromShelf = it })
          }
        }
        Button(
          text = Res.string.gallery_takeover_play,
          onClick = { playing = true },
          enabled = !playing,
          fullWidth = true,
        )
      }
    }
  }
}

@Composable
private fun StandInPlayer(
  label: String,
  televisionRaise: () -> Float,
  onDeckBounds: (Rect) -> Unit,
) {
  val side = Theme.spacing.screenSide
  Ground(Ground.Night, modifier = Modifier.fillMaxSize()) {
    Television(
      Modifier
        .padding(side)
        .fillMaxWidth()
        .graphicsLayer { translationY = -televisionRaise() * (size.height + side.toPx()) },
    ) {
      BlueScreen(Modifier.fillMaxSize())
    }
    Deck(
      readout = stringResource(Res.string.gallery_deck_readout_counter),
      tape = DeckTape(label, SleeveColor.Magenta),
      lid = { 1f },
      modifier =
        Modifier
          .align(Alignment.BottomCenter)
          .padding(Theme.spacing.screenSide)
          .fillMaxWidth()
          .onGloballyPositioned { onDeckBounds(it.boundsInRoot()) },
    )
  }
}

@Composable
private fun rememberSamplePicture(): ImageBitmap {
  val density = LocalDensity.current
  val sky = Theme.colors.secondary
  val sun = Theme.colors.highlight
  val land = Theme.colors.primary
  return remember(density, sky, sun, land) {
    ImageBitmap(PictureWidth, PictureHeight).also { bitmap ->
      CanvasDrawScope().draw(
        density,
        LayoutDirection.Ltr,
        Canvas(bitmap),
        Size(PictureWidth.toFloat(), PictureHeight.toFloat()),
      ) {
        drawRect(sky)
        drawCircle(sun, radius = size.height * SunRadius, center = Offset(size.width * SunX, size.height * SunY))
        drawRect(land, topLeft = Offset(0f, size.height * HorizonY))
      }
    }
  }
}
