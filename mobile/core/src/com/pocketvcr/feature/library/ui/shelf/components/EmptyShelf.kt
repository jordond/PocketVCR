package com.pocketvcr.feature.library.ui.shelf.components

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
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.min
import com.pocketvcr.core.model.tape.shelf.ShelfView
import com.pocketvcr.designsystem.icons.Icons
import com.pocketvcr.designsystem.kit.button.Button
import com.pocketvcr.designsystem.kit.button.ButtonSize
import com.pocketvcr.designsystem.kit.button.Icon
import com.pocketvcr.designsystem.kit.foundation.dashedOutline
import com.pocketvcr.designsystem.kit.text.Tag
import com.pocketvcr.designsystem.motion.LocalReducedMotion
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.feature.library.ui.shelf.ShelfAction
import com.pocketvcr.feature.library.ui.shelf.viewSwitch
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.shelf_add
import com.pocketvcr.resources.shelf_empty_room
import com.pocketvcr.ui.hardware.HardwareColors
import com.pocketvcr.ui.sleeve.BlankSleeve
import com.pocketvcr.ui.sleeve.CaseSlice
import com.pocketvcr.ui.sleeve.SleeveLayout
import com.pocketvcr.ui.sleeve.WoodShelfSlice
import com.pocketvcr.ui.sleeve.rememberShelfGrid
import com.pocketvcr.ui.sleeve.rememberSleeveMeasures
import com.pocketvcr.ui.sleeve.rememberWoodCase
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberRelay
import org.jetbrains.compose.resources.stringResource

// Degrees (design-system.md section 4).
private const val RoomTagTilt = -4f

// A share of the compartment's height.
private const val RoomTagInCompartment = 1f / 3f

private const val EmptyGridRows = 2

private const val CardPictureAspectRatio = 4f / 3f
private const val CardNameShare = 0.78f
private const val CardSecondLineShare = 0.48f

/**
 * Shows the [view] with nothing in it, and the button that adds the first video. The picture is
 * decoration and is not read out. On a screen too short for both, the two scroll.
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
      // Every view is measured and only the tallest's height is kept, so the button holds still across a switch.
      Layout(
        content = {
          ShelfView.entries.forEach { each -> Box { EmptyPicture(each, width) } }
          AnimatedContent(
            targetState = view,
            transitionSpec = { viewSwitch(reducedMotion) },
            contentAlignment = Alignment.Center,
            label = "EmptyShelfView",
          ) { shown ->
            EmptyPicture(shown, width)
          }
        },
        modifier = Modifier.clearAndSetSemantics {},
      ) { measurables, constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val slot = measurables.dropLast(1).maxOf { it.measure(loose).height }
        val shown = measurables.last().measure(loose)
        layout(constraints.maxWidth, maxOf(slot, shown.height)) {
          shown.place((constraints.maxWidth - shown.width) / 2, (maxOf(slot, shown.height) - shown.height) / 2)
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

@Composable
private fun EmptyPicture(
  view: ShelfView,
  width: Dp,
) {
  when (view) {
    ShelfView.Sleeves -> EmptySleeves(width)
    ShelfView.Shelf -> EmptyCase(width)
    ShelfView.Grid -> EmptyCards(width)
  }
}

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

@Composable
private fun EmptyCase(width: Dp) {
  val case = rememberWoodCase()
  val caseWidth = min(width - Theme.spacing.sm * 2, Theme.sizes.shelfCaseMax)
  val perRow = case.spinesPerRow(with(LocalDensity.current) { caseWidth.toPx() })
  val dust = HardwareColors.woodGrain
  val tagTop = Theme.borders.regular * 2 + Theme.sizes.caseFrame + Theme.sizes.caseCompartment * RoomTagInCompartment
  Box(Modifier.width(caseWidth)) {
    Column {
      WoodShelfSlice(CaseSlice.Top)
      WoodShelfSlice(CaseSlice.Compartment, plank = false) {
        repeat(perRow) { Box(Modifier.size(Theme.sizes.spine).dustMark(dust)) }
      }
      WoodShelfSlice(CaseSlice.Bottom)
    }
    Tag(
      text = stringResource(Res.string.shelf_empty_room),
      modifier = Modifier.align(Alignment.TopCenter).padding(top = tagTop),
      tiltDegrees = RoomTagTilt,
    )
  }
}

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

private class EmptyShelfProvider : PreviewParameterProvider<ShelfView> {
  override val values = ShelfView.entries.asSequence()
}

@Preview(widthDp = PreviewSizes.PhoneWidth, heightDp = PreviewSizes.PhoneHeight)
@Composable
private fun EmptyShelfPreview(
  @PreviewParameter(EmptyShelfProvider::class) view: ShelfView,
) {
  PreviewTheme { EmptyShelf(view = view, dispatcher = {}) }
}

@Preview(widthDp = PreviewSizes.LandscapeWidth, heightDp = PreviewSizes.LandscapeHeight)
@Composable
private fun EmptyShelfLandscapePreview() {
  PreviewTheme { EmptyShelf(view = ShelfView.Shelf, dispatcher = {}) }
}

@LargeTextPreview
@Composable
private fun EmptyShelfLargeTextPreview() {
  PreviewTheme { EmptyShelf(view = ShelfView.Shelf, dispatcher = {}) }
}
