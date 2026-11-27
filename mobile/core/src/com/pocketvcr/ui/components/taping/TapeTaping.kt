package com.pocketvcr.ui.components.taping

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.taping_headline
import com.pocketvcr.ui.components.Cassette
import com.pocketvcr.ui.components.CassetteReels
import com.pocketvcr.ui.components.PrintedSleeve
import com.pocketvcr.ui.components.SleeveLayout
import com.pocketvcr.ui.components.SleeveOrigin
import com.pocketvcr.ui.components.SleevePrint
import com.pocketvcr.ui.components.rememberShelfGrid
import com.pocketvcr.ui.components.rememberSleeveMeasures
import com.pocketvcr.ui.components.takeover.Mechanism
import com.pocketvcr.ui.kit.Tag
import com.pocketvcr.ui.kit.Text
import com.pocketvcr.ui.theme.Ground
import com.pocketvcr.ui.theme.LocalColors
import com.pocketvcr.ui.theme.SleeveColor
import com.pocketvcr.ui.theme.Theme
import com.pocketvcr.ui.theme.colors
import org.jetbrains.compose.resources.StringResource
import kotlin.math.roundToInt

private class StarSpec(
  val center: Offset,
  val radius: Float,
)

/** Where each star is, as fractions of the screen's width and height, and its radius as a fraction of the width. */
private val StarSpecs =
  listOf(
    StarSpec(Offset(0.877f, 0.18f), 0.051f),
    StarSpec(Offset(0.126f, 0.62f), 0.038f),
  )

@Immutable
private data class OverlayFrame(
  val size: Size,
  val offset: Offset,
)

/**
 * A picked video being taped, sleeved and put on the shelf, drawn full screen above the
 * navigation display so that it carries on while the grid gives way to the shelf under it.
 * It holds no state: the host feeds it the [stage] and how far through that stage the run is, and
 * removes it when the run ends.
 *
 * [progress] runs from 0 to 1 within [stage] and is read only while drawing and laying out. [print]
 * is what the new sleeve says, and its name is written on the cassette. [cell] is the grid cell the
 * picture leaves and [landing] the sleeve on the shelf that the new one lands on, both in root
 * coordinates. A video from the system picker has no cell, and its picture grows in place. [landing]
 * is read only while drawing and laying out, and is null until the shelf has laid the sleeve out.
 *
 * Once the stage is [TapingStage.onShelf] the shelf draws the sleeve and this draws none, except
 * over a spine or a card, where this fades out as the shelf fades its in. Taps call
 * [onSkip] from [TapingStage.Sleeving] on, and are swallowed before that. Give it the size of the
 * screen with a modifier.
 */
@Composable
internal fun TapeTaping(
  stage: TapingStage,
  progress: () -> Float,
  print: SleevePrint,
  cell: Rect?,
  landing: () -> SleeveOrigin?,
  reducedMotion: Boolean,
  onSkip: () -> Unit,
  modifier: Modifier = Modifier,
  tag: String? = null,
  headline: StringResource = Res.string.taping_headline,
  flight: (() -> TapingFlight?)? = null,
  card: (@Composable BoxScope.() -> Unit)? = null,
) {
  val frame = remember { mutableStateOf(OverlayFrame(Size.Zero, Offset.Zero)) }
  var window by remember { mutableStateOf<Rect?>(null) }
  var headlineBottom by remember { mutableFloatStateOf(0f) }
  val headlineGap = with(LocalDensity.current) { Theme.spacing.sm.toPx() }
  val measures = rememberSleeveMeasures()
  val grid = rememberShelfGrid()
  val cassetteMax = with(LocalDensity.current) { Theme.sizes.takeoverCassetteMax.toPx() }
  val choreography by
    remember(cell, landing, reducedMotion, measures, grid, cassetteMax) {
      derivedStateOf {
        val container = frame.value.size
        TapingChoreography(
          TapingGeometry.of(
            container = container,
            rootOffset = frame.value.offset,
            sleeve = SleeveLayout.of(grid.cellWidth(container.width), measures),
            window = window,
            cell = cell,
            landing = landing(),
            stageTop = if (headlineBottom > 0f) headlineBottom + headlineGap else 0f,
            cassetteMax = cassetteMax,
          ),
          reducedMotion,
        )
      }
    }
  val currentOnSkip by rememberUpdatedState(onSkip)
  val currentStage by rememberUpdatedState(stage)

  Box(
    modifier =
      modifier
        .fillMaxSize()
        .onGloballyPositioned { frame.value = OverlayFrame(it.size.toSize(), it.positionInRoot()) }
        .pointerInput(Unit) { detectTapGestures { if (currentStage.skippable) currentOnSkip() } },
  ) {
    Box(
      Modifier
        .fillMaxSize()
        .graphicsLayer { alpha = choreography.yellowAlpha(stage, progress()) }
        .background(Ground.Takeover.colors.ground),
    )
    if (stage != TapingStage.Landed || choreography.fadesOnShelf) {
      TapingCassette(stage, progress, print) { choreography }
      TapingSleeve(stage, progress, print, { window = it }) { choreography }
    }
    if (stage <= TapingStage.Sleeving) {
      val flightFrame = {
        flight?.invoke()?.let { current ->
          current.cell.picture?.let { picture ->
            choreography.flight(current.cell.bounds.translate(-frame.value.offset), current.progress) to picture
          }
        }
      }
      TapingDecor(stage, progress, print, flightFrame) { choreography }
    }
    if (stage <= TapingStage.Shelving) {
      Headline(stage, progress, tag, headline, { headlineBottom = it - frame.value.offset.y }) { choreography }
    }
    if (card != null) card()
  }
}

@Composable
private fun Headline(
  stage: TapingStage,
  progress: () -> Float,
  tag: String?,
  headline: StringResource,
  onBottom: (Float) -> Unit,
  choreography: () -> TapingChoreography,
) {
  Column(
    modifier =
      Modifier
        .fillMaxWidth()
        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
        .padding(top = Theme.spacing.md)
        .onGloballyPositioned { onBottom(it.positionInRoot().y + it.size.height) }
        .graphicsLayer { alpha = choreography().headlineAlpha(stage, progress()) },
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
  ) {
    if (tag != null) Tag(tag, tiltDegrees = TagTilt)
    Text(
      text = headline,
      modifier = Modifier.fillMaxWidth().clearAndSetSemantics {},
      color = Ground.Takeover.colors.content,
      style = Theme.typography.display,
      textAlign = TextAlign.Center,
      maxLines = 1,
    )
  }
}

private const val TagTilt = -3f

@Composable
private fun TapingCassette(
  stage: TapingStage,
  progress: () -> Float,
  print: SleevePrint,
  choreography: () -> TapingChoreography,
) {
  val reels =
    remember(stage, progress) {
      val wound = { choreography().wound(stage, progress()) }
      CassetteReels(wound = wound, supplyTurns = { Mechanism.windingTurns(wound()) })
    }
  Cassette(
    label = print.name,
    sleeveColor = print.sleeveColor,
    reels = reels,
    elevation = Theme.elevation.lg,
    shadowColor = Ground.Takeover.colors.primary,
    lift = { choreography().cassette(stage, progress()).lift },
    turned = { choreography().cassette(stage, progress()).pose.rotation },
    nameReveal = { choreography().nameReveal(stage, progress()) },
    modifier =
      Modifier
        .clearAndSetSemantics {}
        .layout { measurable, _ ->
          val width = choreography().geometry.cassetteWidth.roundToInt()
          val placeable = measurable.measure(Constraints(minWidth = width, maxWidth = width))
          layout(placeable.width, placeable.height) { placeable.place(IntOffset.Zero) }
        }.graphicsLayer {
          val cassette = choreography().cassette(stage, progress())
          translationX = cassette.pose.center.x - size.width / 2f
          translationY = cassette.pose.center.y - size.height / 2f
          scaleX = cassette.pose.scale
          scaleY = cassette.pose.scale
          rotationZ = cassette.pose.rotation
          alpha = cassette.alpha
        },
  )
}

/**
 * The new sleeve, in the shelf's colours whatever ground it is over. It is laid out at the size it
 * has on the shelf and scaled from its top left, so its print keeps its proportions.
 */
@Composable
private fun TapingSleeve(
  stage: TapingStage,
  progress: () -> Float,
  print: SleevePrint,
  onWindowBounds: (Rect) -> Unit,
  choreography: () -> TapingChoreography,
) {
  val picture = print.picture
  CompositionLocalProvider(LocalColors provides Ground.Paper.colors) {
    PrintedSleeve(
      name = print.name,
      secondLine = print.secondLine,
      duration = print.duration,
      sleeveColor = print.sleeveColor,
      style = print.style,
      stickers = print.stickers,
      modifier =
        Modifier
          .clearAndSetSemantics {}
          .layout { measurable, _ ->
            val sleeve = choreography().geometry.sleeve.sleeve
            val placeable =
              measurable.measure(Constraints.fixed(sleeve.width.roundToInt(), sleeve.height.roundToInt()))
            layout(placeable.width, placeable.height) { placeable.place(IntOffset.Zero) }
          }.graphicsLayer {
            val sleeve = choreography().sleeve(stage, progress())
            transformOrigin = TransformOrigin(0f, 0f)
            translationX = sleeve.topLeft.x
            translationY = sleeve.topLeft.y
            scaleX = sleeve.scale
            scaleY = sleeve.scale
            alpha = sleeve.alpha
          },
      onWindowBounds = onWindowBounds,
      thumbnail =
        if (picture != null) {
          { Image(bitmap = picture, contentDescription = null, contentScale = ContentScale.Crop) }
        } else {
          null
        },
    )
  }
}

@Composable
private fun TapingDecor(
  stage: TapingStage,
  progress: () -> Float,
  print: SleevePrint,
  flight: () -> Pair<PictureFrame, ImageBitmap>?,
  choreography: () -> TapingChoreography,
) {
  val colors = Ground.Takeover.colors
  val fills = remember(colors) { listOf(colors.primary, colors.secondary) }
  val picture = print.picture
  val outlineWidth = Theme.borders.thin
  val raised = Theme.elevation.sm
  Spacer(
    Modifier.fillMaxSize().drawBehind {
      val current = choreography()
      val width = outlineWidth.toPx()
      val raisedPx = raised.toPx()
      if (picture != null && stage == TapingStage.Printing) {
        val frame = current.picture(stage, progress())
        val lift = current.pictureLift(stage, progress()) * raised.toPx()
        drawRect(colors.shadow.copy(alpha = frame.alpha), frame.rect.topLeft + Offset(lift, lift), frame.rect.size)
        drawPicture(picture, frame, colors.outline, width)
      }
      flight()?.let { (frame, image) ->
        drawRect(
          colors.shadow.copy(alpha = frame.alpha),
          frame.rect.topLeft + Offset(raisedPx, raisedPx),
          frame.rect.size,
        )
        drawPicture(image, frame, colors.outline, width)
      }
      drawStars(current, stage, progress(), fills, colors.outline, width)
    },
  )
}

private fun DrawScope.drawStars(
  choreography: TapingChoreography,
  stage: TapingStage,
  progress: Float,
  fills: List<Color>,
  outline: Color,
  outlineWidth: Float,
) {
  val geometry = choreography.geometry
  StarSpecs.forEachIndexed { index, spec ->
    val scale = choreography.starScale(index, stage, progress)
    if (scale > 0f) {
      drawStar(
        center = Offset(geometry.acrossStage(spec.center.x), spec.center.y * geometry.container.height),
        radius = spec.radius * geometry.stageWidth * scale,
        fill = fills[index % fills.size],
        outline = outline,
        outlineWidth = outlineWidth,
      )
    }
  }
}

private class PreviewTaping(
  val stage: TapingStage,
  val progress: Float,
  val reducedMotion: Boolean = false,
)

private class TapingProvider : PreviewParameterProvider<PreviewTaping> {
  override val values =
    sequenceOf(
      PreviewTaping(TapingStage.Printing, progress = 0.4f),
      PreviewTaping(TapingStage.Printing, progress = 1f),
      PreviewTaping(TapingStage.Rolling, progress = 0.5f),
      PreviewTaping(TapingStage.Rolling, progress = 1f),
      PreviewTaping(TapingStage.Sleeving, progress = 0.3f),
      PreviewTaping(TapingStage.Sleeving, progress = 0.7f),
      PreviewTaping(TapingStage.Sleeving, progress = 1f),
      PreviewTaping(TapingStage.Shelving, progress = 0.5f),
      PreviewTaping(TapingStage.Shelving, progress = 1f),
      PreviewTaping(TapingStage.Rolling, progress = 1f, reducedMotion = true),
    )
}

private const val PreviewWidth = 360

@Preview(widthDp = PreviewWidth, heightDp = 720)
@Composable
private fun TapeTapingPreview(
  @PreviewParameter(TapingProvider::class) taping: PreviewTaping,
) {
  Theme {
    val measures = rememberSleeveMeasures()
    val grid = rememberShelfGrid()
    val print = SleevePrint("Aug 14, 2024", "Wednesday evening", "2 min", SleeveColor.Magenta, picture = null)
    val landing =
      with(LocalDensity.current) {
        SleeveLayout
          .of(grid.cellWidth(PreviewWidth.dp.toPx()), measures)
          .origin(Offset(Theme.spacing.screenSide.toPx(), Theme.sizes.remoteWidth.toPx()), print)
      }
    Box(Modifier.fillMaxSize().background(Ground.Paper.colors.ground)) {
      TapeTaping(
        stage = taping.stage,
        progress = { taping.progress },
        print = print,
        cell = null,
        landing = { landing },
        reducedMotion = taping.reducedMotion,
        onSkip = {},
      )
    }
  }
}
