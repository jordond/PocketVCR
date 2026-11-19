package com.pocketvcr.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import com.pocketvcr.core.domain.tape.LabelSticker
import com.pocketvcr.core.domain.tape.SleeveStyle
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.action_more
import com.pocketvcr.resources.cassette_tape_length
import com.pocketvcr.resources.cassette_tape_speed
import com.pocketvcr.resources.tape_actions
import com.pocketvcr.resources.tape_missing
import com.pocketvcr.ui.icons.Icons
import com.pocketvcr.ui.kit.Icon
import com.pocketvcr.ui.kit.IconButton
import com.pocketvcr.ui.kit.OutlineOverlay
import com.pocketvcr.ui.kit.Sticker
import com.pocketvcr.ui.kit.StickerSize
import com.pocketvcr.ui.kit.Tag
import com.pocketvcr.ui.kit.Text
import com.pocketvcr.ui.kit.pressIntoShadow
import com.pocketvcr.ui.kit.rememberPressProgress
import com.pocketvcr.ui.theme.Ground
import com.pocketvcr.ui.theme.LocalContentColor
import com.pocketvcr.ui.theme.ShadowCast
import com.pocketvcr.ui.theme.SleeveColor
import com.pocketvcr.ui.theme.Theme
import com.pocketvcr.ui.theme.colors
import com.pocketvcr.ui.theme.fadedFill
import com.pocketvcr.ui.theme.offsetShadow
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

private const val ThumbnailAspectRatio = 4f / 3f
private const val NameMaxLines = 2
private const val StickerTiltDegrees = 12f
private const val StickerOnSleeveScale = 0.8f
private const val FirstStickerTilt = -8f
private const val SecondStickerTilt = 7f
private const val ScanLinePitchInBorders = 2f
private const val ScanLineWidthInBorders = 0.5f
private const val BlankNameShare = 0.8f
private const val BlankSecondLineShare = 0.5f

/** The top view has its door edge at the bottom, and in a sleeve that edge points right. */
internal const val CassetteOnEndDegrees: Float = -90f

private val Desaturate = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
private val NoPull = { 0f }

/**
 * A tape on the shelf: a white printed slipcase with the cassette showing at its right side
 *. The sleeve prints the picture, a stripe in the [sleeveColor], the tape's [name], a
 * [secondLine] and the [duration]. The name is the date the video was shot unless the user renamed
 * the tape, and the caller formats all three.
 *
 * It takes the width it is given and its height follows from that ([SleeveLayout]), so sleeves in
 * a row are the same height. The sleeve presses into its shadow, which is inside those bounds.
 *
 * [thumbnail] fills a 4:3 window. Without it the window shows blank scan lines, which is also what
 * to show while the picture loads. A tape that is not [available] (its video is missing) has an
 * empty sleeve whose print has lost its colour, with a "Missing" tag in place of the duration; it
 * still reports taps.
 *
 * [sticker] is the text of a small sticker on the sleeve's top corner, which pops in when it
 * appears. [onLongClick] and [onMoreClick] both open the tape's actions; the more button shows only
 * when [onMoreClick] is given, and takes [moreModifier]. [pull] is how far the cassette has been pulled out of the sleeve,
 * from 0 to 1, and is read while drawing.
 *
 * [style] prints the sleeve in a genre's colours, of which [sleeveColor] picks one of four, and
 * [stickers] are stuck on the corners of its picture.
 *
 * A tape of several videos has its stripe cut into one block for each of its [blocks]. Its
 * [secondLine] and its [duration] are in the danger colour when [secondLineDanger] and
 * [durationDanger] say so, for videos that are missing and for one that was not added.
 */
@Composable
fun TapeSleeve(
  name: String,
  secondLine: String,
  duration: String,
  sleeveColor: SleeveColor,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  available: Boolean = true,
  sticker: String? = null,
  onLongClick: (() -> Unit)? = null,
  onMoreClick: (() -> Unit)? = null,
  moreModifier: Modifier = Modifier,
  pull: () -> Float = NoPull,
  style: SleeveStyle = SleeveStyle.Plain,
  stickers: List<LabelSticker> = emptyList(),
  blocks: List<SleeveBlock>? = null,
  secondLineDanger: Boolean = false,
  durationDanger: Boolean = false,
  thumbnail: (@Composable () -> Unit)? = null,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val focused by interactionSource.collectIsFocusedAsState()
  val press = rememberPressProgress(interactionSource)
  val measures = rememberSleeveMeasures()

  Layout(
    content = {
      if (available) {
        Cassette(label = name, sleeveColor = sleeveColor, modifier = Modifier.clearAndSetSemantics {})
      }
      SleeveFace(
        name = name,
        secondLine = secondLine,
        duration = duration,
        sleeveColor = sleeveColor,
        available = available,
        focused = focused,
        sticker = sticker,
        more = if (onMoreClick != null) More.Button(onMoreClick, moreModifier) else More.None,
        style = style,
        stickers = stickers,
        blocks = blocks,
        secondLineDanger = secondLineDanger,
        durationDanger = durationDanger,
        thumbnail = thumbnail,
        modifier =
          Modifier.pressIntoShadow(
            progress = press,
            elevation = Theme.elevation.md,
            shape = rememberSleeveShape(),
            shadowColor = Theme.colors.shadow,
            cast = ShadowCast.Diagonal,
          ),
      )
    },
    modifier =
      modifier.combinedClickable(
        interactionSource = interactionSource,
        indication = null,
        role = Role.Button,
        onLongClickLabel = stringResource(Res.string.tape_actions),
        onLongClick = onLongClick,
        onClick = onClick,
      ),
  ) { measurables, constraints ->
    val width = if (constraints.hasBoundedWidth) constraints.maxWidth else constraints.minWidth
    val layout = SleeveLayout.of(width.toFloat(), measures)
    val sleeve =
      measurables
        .last()
        .measure(Constraints.fixed(layout.sleeve.width.roundToInt(), layout.sleeve.height.roundToInt()))
    val long = layout.cassette.height.roundToInt()
    val cassette =
      measurables
        .first()
        .takeIf { measurables.size > 1 }
        ?.measure(Constraints(minWidth = long, maxWidth = long))

    layout(width, layout.cell.height.roundToInt()) {
      cassette?.placeWithLayer(
        x = (layout.cassette.center.x - cassette.width / 2f).roundToInt(),
        y = (layout.cassette.center.y - cassette.height / 2f).roundToInt(),
      ) {
        val pressed = measures.shadow * press.value
        rotationZ = CassetteOnEndDegrees
        translationX = pressed + layout.hidden * pull().coerceIn(0f, 1f)
        translationY = pressed
      }
      sleeve.place(0, 0)
    }
  }
}

/**
 * The sleeve of a [TapeSleeve] alone, on its shadow, with nothing in it and nothing to press. It
 * fills the size it is given, which is the sleeve's and not the cell's ([SleeveLayout.sleeve]). The
 * takeover draws this while the tape is pulled out of it, and the taping while the tape is
 * put into it. [onWindowBounds] is told where the picture window is, in pixels from the
 * sleeve's top left, whatever the sleeve is scaled by.
 */
@Composable
internal fun PrintedSleeve(
  name: String,
  secondLine: String,
  duration: String,
  sleeveColor: SleeveColor,
  modifier: Modifier = Modifier,
  style: SleeveStyle = SleeveStyle.Plain,
  stickers: List<LabelSticker> = emptyList(),
  blocks: List<SleeveBlock>? = null,
  secondLineDanger: Boolean = false,
  durationDanger: Boolean = false,
  onWindowBounds: ((Rect) -> Unit)? = null,
  thumbnail: (@Composable () -> Unit)? = null,
) {
  SleeveFace(
    name = name,
    secondLine = secondLine,
    duration = duration,
    sleeveColor = sleeveColor,
    available = true,
    focused = false,
    sticker = null,
    more = More.Glyph,
    style = style,
    stickers = stickers,
    blocks = blocks,
    secondLineDanger = secondLineDanger,
    durationDanger = durationDanger,
    thumbnail = thumbnail,
    onWindowBounds = onWindowBounds,
    modifier = modifier.offsetShadow(Theme.elevation.md, rememberSleeveShape(), Theme.colors.shadow),
  )
}

/**
 * A sleeve with nothing printed on it yet, for the empty shelf: the tape length and speed,
 * a blank picture window marked with a "+", a stripe with no colour and two blank lines. There is
 * no cassette in it, so the ground shows through the thumb notch. Like [TapeSleeve] it takes the
 * width of a shelf cell and its height follows. It is decoration, with nothing to press or read.
 */
@Composable
internal fun BlankSleeve(modifier: Modifier = Modifier) {
  val measures = rememberSleeveMeasures()
  val shape = rememberSleeveShape()
  Layout(
    content = { BlankFace(Modifier.offsetShadow(Theme.elevation.md, shape, Theme.colors.shadow)) },
    modifier = modifier.clearAndSetSemantics {},
  ) { measurables, constraints ->
    val width = if (constraints.hasBoundedWidth) constraints.maxWidth else constraints.minWidth
    val layout = SleeveLayout.of(width.toFloat(), measures)
    val sleeve =
      measurables
        .single()
        .measure(Constraints.fixed(layout.sleeve.width.roundToInt(), layout.sleeve.height.roundToInt()))
    layout(width, layout.cell.height.roundToInt()) { sleeve.place(0, 0) }
  }
}

/** The face of a [BlankSleeve]: the print of a missing tape's sleeve with nothing filled in. */
@Composable
private fun BlankFace(modifier: Modifier = Modifier) {
  val colors = Theme.colors
  val paper = Ground.Paper.colors.ground
  val shape = rememberSleeveShape()
  val inset = Theme.borders.regular + Theme.spacing.xs
  val sides = Modifier.padding(horizontal = inset)
  val bar = Modifier.height(Theme.spacing.xs).background(paper, Theme.shapes.xs)

  Box(modifier) {
    Column(
      modifier =
        Modifier
          .fillMaxSize()
          .clip(shape)
          .background(colors.surface)
          .padding(vertical = inset),
      verticalArrangement = Arrangement.spacedBy(Theme.spacing.xxs),
    ) {
      SmallPrint(length = colors.content, speed = colors.contentMuted, modifier = sides)
      Box(
        modifier =
          sides
            .weight(1f, fill = false)
            .fillMaxWidth()
            .aspectRatio(ThumbnailAspectRatio)
            .background(paper)
            .dashedOutline(
              width = Theme.borders.thin,
              color = colors.outline,
              shape = RectangleShape,
              dash = Theme.sizes.dashLength,
              gap = Theme.sizes.dashGap,
            ),
        contentAlignment = Alignment.Center,
      ) {
        Icon(icon = Icons.Add, tint = colors.contentMuted, size = Theme.sizes.iconPlay)
      }
      Column(Modifier.fillMaxWidth()) {
        Band(colors.outline, Theme.borders.thin)
        Band(paper, Theme.spacing.sm)
        // A light grey line, the lightest of the faded accents a missing tape's stripe has.
        Band(SleeveColor.Yellow.fadedFill, Theme.spacing.sm / 2)
        Band(colors.outline, Theme.borders.thin)
      }
      Column(sides.padding(top = Theme.spacing.xxs), verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs)) {
        Box(bar.fillMaxWidth(BlankNameShare))
        Box(bar.fillMaxWidth(BlankSecondLineShare))
      }
    }
    OutlineOverlay(shape = shape, color = colors.outline)
  }
}

@Composable
internal fun rememberSleeveMeasures(): SleeveMeasures {
  val density = LocalDensity.current
  val shadow = Theme.elevation.md
  val cassetteInset = Theme.spacing.xs
  return remember(density, shadow, cassetteInset) {
    with(density) { SleeveMeasures(shadow = shadow.toPx(), cassetteInset = cassetteInset.toPx()) }
  }
}

@Composable
private fun rememberSleeveShape(): Shape {
  val corners = Theme.shapes.xs
  return remember(corners) { SleeveShape(corners) }
}

/**
 * The sleeve's outline: [corners] with a half circle cut from the middle of the right edge, the
 * thumb notch through which the cassette shows.
 */
@Immutable
private data class SleeveShape(
  val corners: Shape,
) : Shape {
  override fun createOutline(
    size: Size,
    layoutDirection: LayoutDirection,
    density: Density,
  ): Outline {
    val body = Path().apply { addOutline(corners.createOutline(size, layoutDirection, density)) }
    val notch =
      Path().apply {
        addOval(Rect(center = Offset(size.width, size.height / 2f), radius = size.width * SleeveNotchInSleeve))
      }
    return Outline.Generic(Path.combine(PathOperation.Difference, body, notch))
  }
}

/** The more button of a sleeve: none, one that is pressed, or only its glyph on a copy of the sleeve. */
@Immutable
private sealed interface More {
  data object None : More

  data object Glyph : More

  data class Button(
    val onClick: () -> Unit,
    val modifier: Modifier,
  ) : More
}

/**
 * Stacks the sleeve's print from the top with [spacing] between, and puts the last item, the tag,
 * at the bottom.
 */
@Immutable
private data class TagAtBottom(
  override val spacing: Dp,
) : Arrangement.Vertical {
  override fun Density.arrange(
    totalSize: Int,
    sizes: IntArray,
    outPositions: IntArray,
  ) {
    val gap = spacing.roundToPx()
    var top = 0
    sizes.forEachIndexed { index, size ->
      outPositions[index] = top
      top += size + gap
    }
    val last = sizes.lastIndex
    if (last >= 0) outPositions[last] = maxOf(outPositions[last], totalSize - sizes[last])
  }
}

@Composable
private fun SleeveFace(
  name: String,
  secondLine: String,
  duration: String,
  sleeveColor: SleeveColor,
  available: Boolean,
  focused: Boolean,
  sticker: String?,
  more: More,
  style: SleeveStyle,
  stickers: List<LabelSticker>,
  blocks: List<SleeveBlock>?,
  secondLineDanger: Boolean,
  durationDanger: Boolean,
  thumbnail: (@Composable () -> Unit)?,
  modifier: Modifier = Modifier,
  onWindowBounds: ((Rect) -> Unit)? = null,
) {
  val colors = Theme.colors
  val ink = remember(style, sleeveColor) { style.ink(sleeveColor) }
  val content = ink?.ink ?: colors.content
  val muted = ink?.mute ?: colors.contentMuted
  val shape = rememberSleeveShape()
  val probe = remember { WindowProbe() }
  val inset = Theme.borders.regular + Theme.spacing.xs
  val gap = Theme.spacing.xxs
  val sides = Modifier.padding(horizontal = inset)

  CompositionLocalProvider(LocalContentColor provides content) {
    Box(modifier) {
      Column(
        modifier =
          Modifier
            .fillMaxSize()
            .then(
              if (onWindowBounds != null) {
                Modifier.onGloballyPositioned {
                  probe.face = it
                  probe.bounds()?.let(onWindowBounds)
                }
              } else {
                Modifier
              },
            ).clip(shape)
            .background(ink?.body ?: colors.surface)
            .padding(vertical = inset),
        verticalArrangement = remember(gap) { TagAtBottom(gap) },
      ) {
        SmallPrint(length = ink?.print ?: content, speed = muted, modifier = sides)
        // The window gives up height before the lines under it do, on a sleeve too small for all of it.
        Thumbnail(
          available = available,
          ink = ink,
          stickers = stickers,
          content = thumbnail,
          modifier =
            sides.weight(1f, fill = false).then(
              if (onWindowBounds != null) {
                Modifier.onGloballyPositioned {
                  probe.window = it
                  probe.bounds()?.let(onWindowBounds)
                }
              } else {
                Modifier
              },
            ),
        )
        if (ink ==
          null
        ) {
          Stripe(sleeveColor = sleeveColor, available = available, blocks = blocks.takeIf { available })
        } else {
          Band(ink = ink, available = available, sleeveColor = sleeveColor, blocks = blocks.takeIf { available })
        }
        Titles(
          name = name,
          secondLine = secondLine,
          muted = if (secondLineDanger && available) colors.danger else muted,
          modifier = sides,
        )
        Box(Modifier.padding(start = inset, end = if (more == More.None) inset else Theme.sizes.touchTarget)) {
          Tag(
            text = if (available) duration else stringResource(Res.string.tape_missing),
            color = if (available && !durationDanger) colors.highlight else colors.danger,
            style = Theme.typography.caption,
          )
        }
      }
      OutlineOverlay(shape = shape, color = if (focused) colors.focusRing else colors.outline)
      if (more != More.None) {
        val button = more as? More.Button
        MoreButton(onClick = button?.onClick, modifier = button?.modifier ?: Modifier)
      }
      if (sticker != null) {
        Sticker(
          text = sticker,
          modifier =
            Modifier
              .align(Alignment.TopEnd)
              .offset(x = Theme.spacing.sm, y = -Theme.spacing.sm),
          tiltDegrees = StickerTiltDegrees,
          size = StickerSize.Small,
        )
      }
    }
  }
}

/** Finds the picture window in the sleeve's face once both have been placed, in either order. */
private class WindowProbe {
  var face: LayoutCoordinates? = null
  var window: LayoutCoordinates? = null

  fun bounds(): Rect? {
    val outer = face?.takeIf { it.isAttached } ?: return null
    val inner = window?.takeIf { it.isAttached } ?: return null
    return outer.localBoundingBoxOf(inner, clipBounds = false)
  }
}

/** The tape length and speed that a blank tape's sleeve has printed on it. They are decoration. */
@Composable
private fun SmallPrint(
  length: Color,
  speed: Color,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier.fillMaxWidth().clearAndSetSemantics {},
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Text(
      text = Res.string.cassette_tape_length,
      modifier = Modifier.alignByBaseline(),
      color = length,
      style = Theme.typography.tag,
      maxLines = 1,
    )
    Text(
      text = Res.string.cassette_tape_speed,
      modifier = Modifier.alignByBaseline(),
      color = speed,
      style = Theme.typography.caption,
      maxLines = 1,
    )
  }
}

/** The picture window. A genre tints the picture, and the tape's [stickers] sit on its corners. */
@Composable
private fun Thumbnail(
  available: Boolean,
  ink: SleeveInk?,
  stickers: List<LabelSticker>,
  content: (@Composable () -> Unit)?,
  modifier: Modifier = Modifier,
) {
  val filter = if (available) ink?.picture else Desaturate
  Box(modifier.fillMaxWidth().aspectRatio(ThumbnailAspectRatio)) {
    Box(
      modifier =
        Modifier
          .matchParentSize()
          .then(if (filter == null) Modifier else Modifier.graphicsLayer { colorFilter = filter }),
      propagateMinConstraints = true,
    ) {
      if (content != null) content() else BlankPicture()
    }
    OutlineOverlay(shape = RectangleShape, color = ink?.frame ?: Theme.colors.outline, width = Theme.borders.thin)
    stickers.take(LabelSticker.MostOnATape).forEachIndexed { index, sticker ->
      val first = index == 0
      LabelStickerDot(
        sticker = sticker,
        modifier =
          Modifier
            .align(if (first) Alignment.TopStart else Alignment.BottomEnd)
            .offset(
              x = if (first) -Theme.spacing.xs else Theme.spacing.xs,
              y = if (first) -Theme.spacing.xxs else Theme.spacing.xs,
            ).graphicsLayer {
              scaleX = StickerOnSleeveScale
              scaleY = StickerOnSleeveScale
              rotationZ = if (first) FirstStickerTilt else SecondStickerTilt
            },
      )
    }
  }
}

/** A genre's band in place of the plain stripe, and as high: its pattern over a line in its accent, between two rules. */
@Composable
private fun Band(
  ink: SleeveInk,
  available: Boolean,
  sleeveColor: SleeveColor,
  blocks: List<SleeveBlock>?,
) {
  Column(
    Modifier.fillMaxWidth().then(if (available) Modifier else Modifier.graphicsLayer { colorFilter = Desaturate }),
  ) {
    Band(ink.frame, Theme.borders.thin)
    Box(
      Modifier
        .fillMaxWidth()
        .height(Theme.spacing.sm)
        .then(
          if (blocks == null) {
            Modifier.drawBehind { drawSleeveBand(ink.band) }
          } else {
            Modifier.drawSleeveBlocks(
              blocks = blocks,
              gap = Theme.sizes.sleeveBlockGap,
              paper = ink.body,
              edge = ink.frame,
              edgeWidth = Theme.borders.thin,
              missing = sleeveColor.fadedFill,
            ) { drawSleeveBand(ink.band) }
          },
        ),
    )
    Band(ink.accent, Theme.spacing.sm / 2)
    Band(ink.frame, Theme.borders.thin)
  }
}

@Composable
private fun BlankPicture() {
  val ground = Theme.colors.contentMuted
  val line = Theme.colors.shadow
  val border = Theme.borders.thin
  Box(
    Modifier.drawBehind {
      drawRect(ground)
      val pitch = border.toPx() * ScanLinePitchInBorders
      val width = border.toPx() * ScanLineWidthInBorders
      var y = pitch / 2
      while (y < size.height) {
        drawLine(line, Offset(0f, y), Offset(size.width, y), strokeWidth = width)
        y += pitch
      }
    },
  )
}

/**
 * The stripe across the whole sleeve: the sleeve colour over a thinner line in its accent, between
 * two rules. It is the only part of the sleeve that takes the tape's colour.
 */
@Composable
private fun Stripe(
  sleeveColor: SleeveColor,
  available: Boolean,
  blocks: List<SleeveBlock>?,
) {
  val rule = Theme.colors.outline
  val accent = sleeveColor.accent
  Column(Modifier.fillMaxWidth()) {
    Band(rule, Theme.borders.thin)
    if (blocks == null) {
      Band(if (available) sleeveColor.fill else sleeveColor.fadedFill, Theme.spacing.sm)
    } else {
      Box(
        Modifier
          .fillMaxWidth()
          .height(Theme.spacing.sm)
          .drawSleeveBlocks(
            blocks = blocks,
            gap = Theme.sizes.sleeveBlockGap,
            paper = Theme.colors.surface,
            edge = sleeveColor.fill,
            edgeWidth = Theme.borders.thin,
            missing = sleeveColor.fadedFill,
          ) { drawRect(sleeveColor.fill) },
      )
    }
    Band(if (available) accent.fill else accent.fadedFill, Theme.spacing.sm / 2)
    Band(rule, Theme.borders.thin)
  }
}

@Composable
private fun Band(
  color: Color,
  height: Dp,
) {
  Box(Modifier.fillMaxWidth().height(height).background(color))
}

@Composable
private fun Titles(
  name: String,
  secondLine: String,
  muted: Color,
  modifier: Modifier = Modifier,
) {
  Column(modifier) {
    Text(
      text = name,
      style = Theme.typography.cardTitle,
      overflow = TextOverflow.Ellipsis,
      maxLines = NameMaxLines,
    )
    Text(
      text = secondLine,
      color = muted,
      style = Theme.typography.caption,
      overflow = TextOverflow.Ellipsis,
      maxLines = 1,
    )
  }
}

/**
 * The round more button on the sleeve's bottom right corner, set out past the corner so part of it
 * stands off the sleeve. Without [onClick] it is only drawn, and is not announced.
 */
@Composable
private fun BoxScope.MoreButton(
  onClick: (() -> Unit)?,
  modifier: Modifier = Modifier,
) {
  val place = modifier.align(Alignment.BottomEnd).offset(x = Theme.spacing.sm, y = Theme.spacing.sm)
  if (onClick != null) {
    IconButton(
      icon = Icons.PictureControls,
      contentDescription = stringResource(Res.string.action_more),
      onClick = onClick,
      modifier = place,
      elevation = Theme.elevation.sm,
      fill = Theme.colors.primary,
      tint = Theme.colors.onPrimary,
    )
  } else {
    val shape = Theme.shapes.circle
    Box(place.size(Theme.sizes.touchTarget).clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
      Box(
        modifier =
          Modifier
            .size(Theme.sizes.controlSmall)
            .offsetShadow(Theme.elevation.sm, shape, Theme.colors.shadow)
            .background(Theme.colors.primary, shape)
            .border(Theme.borders.regular, Theme.colors.outline, shape),
        contentAlignment = Alignment.Center,
      ) {
        Icon(icon = Icons.PictureControls, tint = Theme.colors.onPrimary)
      }
    }
  }
}

private class PreviewSleeve(
  val name: String,
  val sleeveColor: SleeveColor,
  val available: Boolean = true,
  val sticker: String? = null,
  val picture: Boolean = true,
  val pull: Float = 0f,
)

private class TapeSleeveProvider : PreviewParameterProvider<PreviewSleeve> {
  override val values =
    sequenceOf(
      PreviewSleeve(name = "Aug 14, 2024", sleeveColor = SleeveColor.Magenta),
      PreviewSleeve(name = "Cottage weekend", sleeveColor = SleeveColor.Teal),
      PreviewSleeve(name = "Dec 25, 2023", sleeveColor = SleeveColor.Yellow),
      PreviewSleeve(name = "Nana at 80", sleeveColor = SleeveColor.InkSoft),
      PreviewSleeve(name = "Road trip", sleeveColor = SleeveColor.Teal, sticker = "New"),
      PreviewSleeve(name = "Mar 2, 2023", sleeveColor = SleeveColor.Magenta, available = false),
      PreviewSleeve(name = "First steps", sleeveColor = SleeveColor.Magenta, picture = false),
      PreviewSleeve(name = "Grandma and grandpa anniversary", sleeveColor = SleeveColor.InkSoft),
      PreviewSleeve(name = "Aug 14, 2024", sleeveColor = SleeveColor.Magenta, pull = 1f),
    )
}

@Preview(widthDp = 206)
@Composable
private fun TapeSleevePreview(
  @PreviewParameter(TapeSleeveProvider::class) sleeve: PreviewSleeve,
) {
  Theme {
    Box(Modifier.background(Theme.colors.ground).padding(Theme.spacing.lg)) {
      TapeSleeve(
        name = sleeve.name,
        secondLine = "Wednesday evening",
        duration = "12 min",
        sleeveColor = sleeve.sleeveColor,
        onClick = {},
        available = sleeve.available,
        sticker = sleeve.sticker,
        onMoreClick = {},
        pull = { sleeve.pull },
        thumbnail = if (sleeve.picture) ({ BlueScreen() }) else null,
      )
    }
  }
}

@Preview(widthDp = 206)
@Composable
private fun BlankSleevePreview() {
  Theme {
    Box(Modifier.background(Theme.colors.ground).padding(Theme.spacing.lg)) {
      BlankSleeve()
    }
  }
}
