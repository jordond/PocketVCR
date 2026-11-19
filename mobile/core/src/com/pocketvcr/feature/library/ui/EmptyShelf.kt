package com.pocketvcr.feature.library.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.min
import com.pocketvcr.core.domain.tape.ShelfView
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.shelf_add
import com.pocketvcr.resources.shelf_empty_room
import com.pocketvcr.ui.components.BlankSleeve
import com.pocketvcr.ui.components.CasePart
import com.pocketvcr.ui.components.HardwareColors
import com.pocketvcr.ui.components.SleeveLayout
import com.pocketvcr.ui.components.WoodShelfSlice
import com.pocketvcr.ui.components.dashedOutline
import com.pocketvcr.ui.components.rememberShelfGrid
import com.pocketvcr.ui.components.rememberSleeveMeasures
import com.pocketvcr.ui.components.rememberWoodCase
import com.pocketvcr.ui.icons.Icons
import com.pocketvcr.ui.kit.Button
import com.pocketvcr.ui.kit.ButtonSize
import com.pocketvcr.ui.kit.Icon
import com.pocketvcr.ui.kit.Tag
import com.pocketvcr.ui.locals.LocalReducedMotion
import com.pocketvcr.ui.theme.Theme
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberRelay
import org.jetbrains.compose.resources.stringResource

/** How far the "Room for rent" tag is tipped, in degrees (design-system.md section 4). */
private const val RoomTagTilt = -4f

/** How far down the compartment the "Room for rent" tag hangs, as a share of its height. */
private const val RoomTagInCompartment = 1f / 3f

/** How many rows of empty cards the Grid view's picture has. */
private const val EmptyGridRows = 2

private const val CardPictureAspectRatio = 4f / 3f
private const val CardNameShare = 0.78f
private const val CardSecondLineShare = 0.48f

/**
 * The shelf with no tapes on it: a picture of the [view] with nothing in it, and the button
 * that adds the first video. There are no words but the button's, and the Shelf view's tag. The
 * picture is decoration and is not read out; it fades from one view to the next as the tapes do.
 * On a screen too short for both, the two scroll.
 */
@Composable
internal fun EmptyShelf(
  view: ShelfView,
  dispatcher: Dispatcher<ShelfAction>,
  modifier: Modifier = Modifier,
) {
  val reducedMotion = LocalReducedMotion.current
  BoxWithConstraints(modifier.fillMaxSize()) {
    val width = maxWidth
    Column(
      modifier =
        Modifier
          .verticalScroll(rememberScrollState())
          .fillMaxWidth()
          .heightIn(min = maxHeight)
          .padding(vertical = Theme.spacing.xl),
      verticalArrangement = Arrangement.spacedBy(Theme.spacing.xl, Alignment.CenterVertically),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      AnimatedContent(
        targetState = view,
        modifier = Modifier.clearAndSetSemantics {},
        transitionSpec = { viewSwitch(reducedMotion) },
        contentAlignment = Alignment.Center,
        label = "EmptyShelfView",
      ) { shown ->
        when (shown) {
          ShelfView.Sleeves -> EmptySleeves(width)
          ShelfView.Shelf -> EmptyCase(width)
          ShelfView.Grid -> EmptyCards(width)
        }
      }
      Button(
        text = Res.string.shelf_add,
        onClick = dispatcher.rememberRelay(ShelfAction.AddVideo),
        size = ButtonSize.Large,
        leadingIcon = Icons.Add,
      )
    }
  }
}

/**
 * The Sleeves view with nothing on it: a blank sleeve and, beside it, the outline of where the
 * next one goes, each as wide as a cell of the view at this [width].
 */
@Composable
private fun EmptySleeves(width: Dp) {
  val density = LocalDensity.current
  val grid = rememberShelfGrid()
  val measures = rememberSleeveMeasures()
  val cellPx = grid.cellWidth(with(density) { width.toPx() })
  val layout = SleeveLayout.of(cellPx, measures)
  val cell = with(density) { cellPx.toDp() }
  Row(horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sleeveGap)) {
    BlankSleeve(Modifier.width(cell))
    Box(Modifier.width(cell)) {
      with(density) {
        Box(
          Modifier
            .size(layout.sleeve.width.toDp(), layout.sleeve.height.toDp())
            .emptyOutline(Theme.colors.outline),
        )
      }
    }
  }
}

/**
 * The Shelf view with nothing on it: one bare compartment of the case, as wide as the view draws
 * it at this [width], with dust marks where the tapes stood and a tag that says there is room.
 */
@Composable
private fun EmptyCase(width: Dp) {
  val case = rememberWoodCase()
  val caseWidth = min(width - Theme.spacing.sm * 2, Theme.sizes.shelfCaseMax)
  val perRow = case.spinesPerRow(with(LocalDensity.current) { caseWidth.toPx() })
  val dust = HardwareColors.woodGrain
  val tagTop = Theme.borders.regular * 2 + Theme.sizes.caseFrame + Theme.sizes.caseCompartment * RoomTagInCompartment
  Box(Modifier.width(caseWidth)) {
    Column {
      WoodShelfSlice(CasePart.Top)
      WoodShelfSlice(CasePart.Compartment, plank = false) {
        repeat(perRow) { Box(Modifier.size(Theme.sizes.spine).dustMark(dust)) }
      }
      WoodShelfSlice(CasePart.Bottom)
    }
    Tag(
      text = stringResource(Res.string.shelf_empty_room),
      modifier = Modifier.align(Alignment.TopCenter).padding(top = tagTop),
      tiltDegrees = RoomTagTilt,
    )
  }
}

/**
 * The Grid view with nothing on it: two rows of card outlines, as many to a row as the view has at
 * this [width], the first with a "+" where its picture goes.
 */
@Composable
private fun EmptyCards(width: Dp) {
  val density = LocalDensity.current
  val grid = rememberShelfGrid()
  val side = Theme.spacing.screenSide
  val gap = Theme.spacing.sm
  // One column more than the Sleeves view, as TapePictureGrid has.
  val columns = grid.columns(with(density) { width.toPx() }) + 1
  val card = (width - side * 2 - gap * (columns - 1)) / columns
  Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.md)) {
    repeat(EmptyGridRows) { row ->
      Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
        repeat(columns) { column ->
          EmptyCard(first = row == 0 && column == 0, modifier = Modifier.width(card))
        }
      }
    }
  }
}

/** The outline of a [com.pocketvcr.ui.components.TapeCard], as big as one, with blank lines for its text. */
@Composable
private fun EmptyCard(
  first: Boolean,
  modifier: Modifier = Modifier,
) {
  val density = LocalDensity.current
  val outline = Theme.colors.outline
  val rule = Theme.borders.regular
  val bar = Modifier.height(Theme.spacing.xs).background(Theme.colors.surface, Theme.shapes.xs)
  val nameLine =
    with(density) {
      Theme.typography.label.lineHeight
        .toDp()
    }
  val secondLine =
    with(density) {
      Theme.typography.caption.lineHeight
        .toDp()
    }
  Column(modifier.emptyOutline(outline, Theme.shapes.sm)) {
    Box(
      Modifier.fillMaxWidth().aspectRatio(CardPictureAspectRatio),
      contentAlignment = Alignment.Center,
    ) {
      if (first) Icon(icon = Icons.Add, tint = Theme.colors.content, size = Theme.sizes.iconPlay)
    }
    // Where the card's rule and band are, the rule dashed and the band left out.
    Box(
      Modifier
        .fillMaxWidth()
        .height(rule + Theme.sizes.cardBand)
        .dashedRule(outline, rule),
    )
    Column(Modifier.fillMaxWidth().padding(Theme.spacing.xs)) {
      Box(Modifier.height(nameLine), contentAlignment = Alignment.CenterStart) {
        Box(bar.fillMaxWidth(CardNameShare))
      }
      Box(Modifier.height(secondLine), contentAlignment = Alignment.CenterStart) {
        Box(bar.fillMaxWidth(CardSecondLineShare))
      }
    }
  }
}

/** The dashed outline of an empty place where a thing will go (design-system.md section 4). */
@Composable
private fun Modifier.emptyOutline(
  color: Color,
  shape: Shape = Theme.shapes.xs,
): Modifier =
  dashedOutline(
    width = Theme.borders.regular,
    color = color,
    shape = shape,
    dash = Theme.sizes.dashLength,
    gap = Theme.sizes.dashGap,
  )

/** A dashed line across the top, [width] thick, in the dashes of [emptyOutline]. */
@Composable
private fun Modifier.dashedRule(
  color: Color,
  width: Dp,
): Modifier {
  val dash = Theme.sizes.dashLength
  val gap = Theme.sizes.dashGap
  return drawBehind {
    val y = width.toPx() / 2f
    drawLine(
      color = color,
      start = Offset(0f, y),
      end = Offset(size.width, y),
      strokeWidth = width.toPx(),
      pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash.toPx(), gap.toPx())),
    )
  }
}

/**
 * Where a tape stood on the plank and left a clean patch in the dust: a dashed outline of its
 * spine, open at the bottom where it stood.
 */
@Composable
private fun Modifier.dustMark(color: Color): Modifier {
  val width = Theme.borders.thin
  val dash = Theme.sizes.dashLength
  val gap = Theme.sizes.dashGap
  return drawBehind {
    val stroke = width.toPx()
    val half = stroke / 2f
    val path =
      Path().apply {
        moveTo(half, size.height)
        lineTo(half, half)
        lineTo(size.width - half, half)
        lineTo(size.width - half, size.height)
      }
    drawPath(
      path,
      color,
      style = Stroke(width = stroke, pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash.toPx(), gap.toPx()))),
    )
  }
}
