package com.pocketvcr.ui.sleeve

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import com.pocketvcr.designsystem.icons.Icons
import com.pocketvcr.designsystem.kit.button.Icon
import com.pocketvcr.designsystem.kit.foundation.OutlineOverlay
import com.pocketvcr.designsystem.kit.foundation.dashedOutline
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.SleeveColor
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.designsystem.theme.colors
import com.pocketvcr.designsystem.theme.fadedFill
import com.pocketvcr.designsystem.theme.offsetShadow
import kotlin.math.roundToInt

private const val BlankNameShare = 0.8f
private const val BlankSecondLineShare = 0.5f

/**
 * Takes the width of a shelf cell, as [TapeSleeve] does, and its height follows. It is decoration, with nothing to
 * press or read.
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
        PlainBand(colors.outline, Theme.borders.thin)
        PlainBand(paper, Theme.spacing.sm)
        // The lightest of the faded accents a missing tape's stripe has.
        PlainBand(SleeveColor.Yellow.fadedFill, Theme.spacing.sm / 2)
        PlainBand(colors.outline, Theme.borders.thin)
      }
      Column(sides.padding(top = Theme.spacing.xxs), verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs)) {
        Box(bar.fillMaxWidth(BlankNameShare))
        Box(bar.fillMaxWidth(BlankSecondLineShare))
      }
    }
    OutlineOverlay(shape = shape, color = colors.outline)
  }
}

@Preview
@Composable
private fun BlankSleevePreview() {
  PreviewTheme(ground = Ground.Aisle, fillWindow = false) {
    BlankSleeve(Modifier.width(Theme.sizes.shelfCellMin))
  }
}
