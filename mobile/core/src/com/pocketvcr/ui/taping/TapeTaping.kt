package com.pocketvcr.ui.taping

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.zIndex
import com.pocketvcr.core.model.tape.TapeCase
import com.pocketvcr.designsystem.kit.foundation.ProvideGround
import com.pocketvcr.designsystem.kit.text.Tag
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.preview.WindowPreviews
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.SleeveColor
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.designsystem.theme.colors
import com.pocketvcr.designsystem.theme.fadedFill
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.taping_headline
import com.pocketvcr.ui.hardware.cassette.Cassette
import com.pocketvcr.ui.hardware.cassette.CassetteReels
import com.pocketvcr.ui.sequence.OverlayFrame
import com.pocketvcr.ui.sequence.fixedSize
import com.pocketvcr.ui.sequence.fixedWidth
import com.pocketvcr.ui.sleeve.OpenTray
import com.pocketvcr.ui.sleeve.PrintedSleeve
import com.pocketvcr.ui.sleeve.SleeveLayout
import com.pocketvcr.ui.sleeve.SleeveOrigin
import com.pocketvcr.ui.sleeve.SleevePrint
import com.pocketvcr.ui.sleeve.SwingingLid
import com.pocketvcr.ui.sleeve.labelStripes
import com.pocketvcr.ui.sleeve.rememberShelfGrid
import com.pocketvcr.ui.sleeve.rememberSleeveMeasures
import com.pocketvcr.ui.takeover.TakeoverMechanism
import com.pocketvcr.ui.takeover.posedAs
import org.jetbrains.compose.resources.StringResource

private class StarSpec(
  val center: Offset,
  val radius: Float,
)

// Fractions of the screen's width and height. The radius is a fraction of the width.
private val StarSpecs =
  listOf(
    StarSpec(Offset(0.877f, 0.18f), 0.051f),
    StarSpec(Offset(0.126f, 0.62f), 0.038f),
  )

/**
 * Draws above the navigation display, so it carries on while the grid gives way to the shelf under it. It holds no
 * state: the host feeds it [stage] and [progress], and removes it when the run ends. Give it the size of the screen
 * with a modifier.
 *
 * [cell] and [landing] are in root coordinates. A video from the system picker has no cell, and its picture grows in
 * place. [progress] and [landing] are read only while drawing and laying out, and [landing] is null until the shelf has
 * laid the sleeve out. Once [TapingStage.onShelf] the shelf draws the sleeve, except over a spine or a card, where this
 * fades out as the shelf fades its in. With [beats], the videos of an add of several are gathered into a stack and
 * wound on one at a time. Taps call [onSkip] from [TapingStage.Sleeving] on, and are swallowed before.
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
  beats: TapingBeats? = null,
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
    remember(cell, landing, reducedMotion, measures, grid, cassetteMax, beats != null, print.case) {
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
            raised = beats != null,
            cased = print.case == TapeCase.Clamshell,
          ),
          reducedMotion,
          gathers = beats != null,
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
      if (print.case == TapeCase.Clamshell) {
        // In a box of their own, so the lid's place over the tape puts it over nothing else.
        Box(Modifier.fillMaxSize()) {
          TapingCase(stage, progress, print, { window = it }) { choreography }
          TapingCassette(stage, progress, print, beats) { choreography }
        }
      } else {
        TapingCassette(stage, progress, print, beats) { choreography }
        TapingSleeve(stage, progress, print, { window = it }) { choreography }
      }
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
    if (beats != null && stage <= TapingStage.Rolling && !reducedMotion) {
      TapingStack(stage, progress, beats, { frame.value.offset }) { choreography }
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
  beats: TapingBeats?,
  choreography: () -> TapingChoreography,
) {
  val reels =
    remember(stage, progress, beats) {
      val wound = { beats?.wound() ?: choreography().wound(stage, progress()) }
      CassetteReels(wound = wound, supplyTurns = { TakeoverMechanism.windingTurns(wound()) })
    }
  val missing = print.sleeveColor.fadedFill
  val stripes = remember(print.blocks, missing) { print.blocks?.labelStripes(missing) }
  Cassette(
    label = print.name,
    sleeveColor = print.sleeveColor,
    stripes = { beats?.stripes() ?: stripes },
    reels = reels,
    elevation = Theme.elevation.lg,
    shadowColor = Ground.Takeover.colors.primary,
    lift = { choreography().cassette(stage, progress()).lift },
    turned = { choreography().cassette(stage, progress()).pose.rotation },
    nameReveal = { choreography().nameReveal(stage, progress()) },
    modifier =
      Modifier
        .clearAndSetSemantics {}
        .fixedWidth { choreography().geometry.cassetteWidth }
        .posedAs { choreography().cassette(stage, progress()) },
  )
}

// Laid out at its shelf size and scaled from its top left, so its print keeps its proportions.
@Composable
private fun TapingSleeve(
  stage: TapingStage,
  progress: () -> Float,
  print: SleevePrint,
  onWindowBounds: (Rect) -> Unit,
  choreography: () -> TapingChoreography,
) {
  val picture = print.picture
  ProvideGround(Ground.Paper) {
    PrintedSleeve(
      name = print.name,
      secondLine = print.secondLine,
      duration = print.duration,
      sleeveColor = print.sleeveColor,
      style = print.style,
      stickers = print.stickers,
      blocks = print.blocks,
      secondLineDanger = print.secondLineDanger,
      durationDanger = print.durationDanger,
      modifier =
        Modifier
          .clearAndSetSemantics {}
          .fixedSize {
            choreography()
              .geometry.sleeve.sleeve.size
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

/**
 * Draws the members' case in two layers about the cassette, which is drawn after it: the tray under the tape, and the
 * lid under it while open and over it from a quarter turn to shut. Placed as [TapingSleeve] is.
 */
@Composable
private fun TapingCase(
  stage: TapingStage,
  progress: () -> Float,
  print: SleevePrint,
  onWindowBounds: (Rect) -> Unit,
  choreography: () -> TapingChoreography,
) {
  val covers by remember(stage, progress) { derivedStateOf { choreography().lid(stage, progress())?.covers ?: true } }
  val placed =
    Modifier
      .clearAndSetSemantics {}
      .fixedSize { choreography().geometry.box.size }
      .graphicsLayer {
        val case = choreography().sleeve(stage, progress())
        transformOrigin = TransformOrigin(0f, 0f)
        translationX = case.topLeft.x
        translationY = case.topLeft.y
        scaleX = case.scale
        scaleY = case.scale
        alpha = case.alpha
      }
  OpenTray(placed)
  SwingingLid(
    print = print,
    angle = { choreography().lid(stage, progress())?.angle ?: 0f },
    modifier = placed.zIndex(if (covers) 1f else 0f),
    onWindowBounds = onWindowBounds,
  )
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

private class PreviewTapeTaping(
  val stage: TapingStage,
  val progress: Float,
  val reducedMotion: Boolean = false,
  val case: TapeCase = TapeCase.Sleeve,
)

private class TapeTapingProvider : PreviewParameterProvider<PreviewTapeTaping> {
  override val values =
    sequenceOf(
      PreviewTapeTaping(TapingStage.Printing, progress = 0.4f),
      PreviewTapeTaping(TapingStage.Printing, progress = 1f),
      PreviewTapeTaping(TapingStage.Rolling, progress = 0.5f),
      PreviewTapeTaping(TapingStage.Rolling, progress = 1f),
      PreviewTapeTaping(TapingStage.Sleeving, progress = 0.3f),
      PreviewTapeTaping(TapingStage.Sleeving, progress = 0.7f),
      PreviewTapeTaping(TapingStage.Sleeving, progress = 1f),
      PreviewTapeTaping(TapingStage.Shelving, progress = 0.5f),
      PreviewTapeTaping(TapingStage.Shelving, progress = 1f),
      PreviewTapeTaping(TapingStage.Rolling, progress = 1f, reducedMotion = true),
      PreviewTapeTaping(TapingStage.Sleeving, progress = 0.4f, case = TapeCase.Clamshell),
      PreviewTapeTaping(TapingStage.Sleeving, progress = 0.85f, case = TapeCase.Clamshell),
    )
}

@Composable
private fun TapeTapingSample(taping: PreviewTapeTaping) {
  BoxWithConstraints(Modifier.fillMaxSize()) {
    val measures = rememberSleeveMeasures()
    val grid = rememberShelfGrid()
    val print =
      SleevePrint(
        "Aug 14, 2024",
        "Wednesday evening",
        "2 min",
        SleeveColor.Magenta,
        picture = null,
        case = taping.case,
      )
    val landing =
      with(LocalDensity.current) {
        SleeveLayout
          .of(grid.cellWidth(maxWidth.toPx()), measures)
          .origin(Offset(Theme.spacing.screenSide.toPx(), Theme.sizes.remoteWidth.toPx()), print)
      }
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

@WindowPreviews
@Composable
private fun TapeTapingPreview(
  @PreviewParameter(TapeTapingProvider::class) taping: PreviewTapeTaping,
) {
  PreviewTheme { TapeTapingSample(taping) }
}

@LargeTextPreview
@Composable
private fun TapeTapingLargeTextPreview() {
  PreviewTheme {
    TapeTapingSample(PreviewTapeTaping(TapingStage.Rolling, progress = 0.5f))
  }
}
