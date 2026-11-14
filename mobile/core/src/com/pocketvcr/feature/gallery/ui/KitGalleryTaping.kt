package com.pocketvcr.feature.gallery.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.LayoutDirection
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.gallery_cassette_label
import com.pocketvcr.resources.gallery_section_taping
import com.pocketvcr.resources.gallery_sleeve_dated_duration
import com.pocketvcr.resources.gallery_sleeve_dated_second
import com.pocketvcr.resources.gallery_takeover_play
import com.pocketvcr.resources.gallery_takeover_progress
import com.pocketvcr.resources.gallery_takeover_reduced
import com.pocketvcr.resources.gallery_takeover_stage
import com.pocketvcr.resources.gallery_taping_from_grid
import com.pocketvcr.resources.gallery_taping_landed
import com.pocketvcr.resources.gallery_taping_printing
import com.pocketvcr.resources.gallery_taping_rolling
import com.pocketvcr.resources.gallery_taping_shelving
import com.pocketvcr.resources.gallery_taping_sleeving
import com.pocketvcr.resources.shelf_sticker_new
import com.pocketvcr.ui.components.SleeveLayout
import com.pocketvcr.ui.components.SleeveOrigin
import com.pocketvcr.ui.components.SleevePrint
import com.pocketvcr.ui.components.TapeSleeve
import com.pocketvcr.ui.components.rememberShelfGrid
import com.pocketvcr.ui.components.rememberSleeveMeasures
import com.pocketvcr.ui.components.taping.TapeTaping
import com.pocketvcr.ui.components.taping.TapingStage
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

private val TapingStage.label: StringResource
  get() =
    when (this) {
      TapingStage.Printing -> Res.string.gallery_taping_printing
      TapingStage.Rolling -> Res.string.gallery_taping_rolling
      TapingStage.Sleeving -> Res.string.gallery_taping_sleeving
      TapingStage.Shelving -> Res.string.gallery_taping_shelving
      TapingStage.Landed -> Res.string.gallery_taping_landed
    }

@Composable
internal fun TapingSamples() {
  var stage by remember { mutableStateOf(TapingStage.Printing) }
  var scrub by remember { mutableFloatStateOf(0f) }
  var playing by remember { mutableStateOf(false) }
  var reduced by remember { mutableStateOf(false) }
  var fromGrid by remember { mutableStateOf(true) }
  var cell by remember { mutableStateOf<Rect?>(null) }
  var landing by remember { mutableStateOf<SleeveOrigin?>(null) }
  val played = rememberPhaseProgress(key = stage to playing, length = stage.length)
  val print =
    SleevePrint(
      name = stringResource(Res.string.gallery_cassette_label),
      secondLine = stringResource(Res.string.gallery_sleeve_dated_second),
      duration = stringResource(Res.string.gallery_sleeve_dated_duration),
      sleeveColor = SleeveColor.Magenta,
      picture = rememberSamplePicture(),
    )

  LaunchedEffect(playing, stage) {
    if (playing) {
      delay(stage.length)
      val next = stage.following
      if (next == null) playing = false else stage = next
    }
  }

  Column(
    modifier =
      Modifier
        .fillMaxWidth()
        .padding(horizontal = Theme.spacing.screenSide, vertical = Theme.spacing.xxl),
    verticalArrangement = Arrangement.spacedBy(Theme.spacing.xl),
  ) {
    SampleGroup(Res.string.gallery_section_taping) {
      Box(
        Modifier
          .widthIn(max = Theme.sizes.dialogMaxWidth)
          .fillMaxWidth()
          .aspectRatio(PhoneAspectRatio)
          .border(Theme.borders.regular, Theme.colors.outline, Theme.shapes.md)
          .clipToBounds(),
      ) {
        StandInShelf(
          print = print,
          landed = stage.onShelf(reduced),
          onCell = { cell = it },
          onLanding = { landing = it },
        )
        TapeTaping(
          stage = stage,
          progress = if (playing) played else ({ scrub }),
          print = print,
          cell = cell.takeIf { fromGrid },
          landing = { landing },
          reducedMotion = reduced,
          onSkip = {
            playing = false
            stage = TapingStage.Landed
            scrub = 1f
          },
        )
      }
      RadioGroup(
        value = stage,
        onValueChange = {
          stage = it
          playing = false
        },
        options = TapingStage.entries,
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
        LabelledControl(Res.string.gallery_taping_from_grid) {
          Switch(checked = fromGrid, onCheckedChange = { fromGrid = it })
        }
      }
      Button(
        text = Res.string.gallery_takeover_play,
        onClick = {
          stage = TapingStage.Printing
          playing = true
        },
        enabled = !playing,
        fullWidth = true,
      )
    }
  }
}

/** A shelf with the one slot the sleeve lands on, and the grid cell its picture leaves. */
@Composable
private fun StandInShelf(
  print: SleevePrint,
  landed: Boolean,
  onCell: (Rect) -> Unit,
  onLanding: (SleeveOrigin) -> Unit,
) {
  val measures = rememberSleeveMeasures()
  val grid = rememberShelfGrid()
  val picture = print.picture
  Ground(Ground.Paper, modifier = Modifier.fillMaxSize()) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
      val cellWidth = with(LocalDensity.current) { grid.cellWidth(constraints.maxWidth.toFloat()).toDp() }
      TapeSleeve(
        name = print.name,
        secondLine = print.secondLine,
        duration = print.duration,
        sleeveColor = print.sleeveColor,
        onClick = {},
        modifier =
          Modifier
            .padding(Theme.spacing.screenSide)
            .width(cellWidth)
            .onGloballyPositioned {
              onLanding(SleeveLayout.of(it.size.width.toFloat(), measures).origin(it.positionInRoot(), print))
            }.graphicsLayer { alpha = if (landed) 1f else 0f },
        sticker = if (landed) stringResource(Res.string.shelf_sticker_new) else null,
        thumbnail =
          if (picture != null) {
            { Image(bitmap = picture, contentDescription = null, contentScale = ContentScale.Crop) }
          } else {
            null
          },
      )
      Box(
        Modifier
          .align(Alignment.BottomEnd)
          .padding(Theme.spacing.screenSide)
          .size(Theme.sizes.touchTarget * 2)
          .border(Theme.borders.thin, Theme.colors.outline)
          .onGloballyPositioned { onCell(it.boundsInRoot()) },
      )
    }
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
