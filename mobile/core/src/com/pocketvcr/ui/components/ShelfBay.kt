package com.pocketvcr.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.HorizontalAlignmentLine
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.constrainHeight
import com.pocketvcr.core.domain.store.Pack
import com.pocketvcr.core.domain.store.PackKind
import com.pocketvcr.ui.kit.Ground
import com.pocketvcr.ui.kit.Surface
import com.pocketvcr.ui.kit.Text
import com.pocketvcr.ui.kit.pressIntoShadow
import com.pocketvcr.ui.theme.Ground
import com.pocketvcr.ui.theme.LocalColors
import com.pocketvcr.ui.theme.LocalContentColor
import com.pocketvcr.ui.theme.ShadowCast
import com.pocketvcr.ui.theme.Theme
import com.pocketvcr.ui.theme.colors
import com.pocketvcr.ui.theme.offsetShadow
import kotlin.math.max

/** Where the things in a [ShelfBay] stand: the top of its plank. The lowest mark wins. */
private val ShelfLine = HorizontalAlignmentLine(::max)

/**
 * Marks the foot of this as where it stands in a [ShelfBay], so the bay runs its plank under it
 * and what follows it in the same column hangs below the plank, on the shelf's edge. Leave
 * [shelfPlankHeight] between the two for the plank to show through.
 */
fun Modifier.standsOnShelf(): Modifier =
  layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    layout(placeable.width, placeable.height, mapOf(ShelfLine to placeable.height)) {
      placeable.place(0, 0)
    }
  }

/** How tall a shelf's plank is with the rule above it and the rule under it. */
@Composable
fun shelfPlankHeight() = Theme.sizes.shelfPlank + Theme.borders.regular * 2

/**
 * One shelf of the store: a paper back panel in an ink outline, with a white plank across
 * it that its [content] stands on. The plank runs along the bay's foot, under the content, unless
 * something in the content [standsOnShelf]: then it runs there, and the rest of the content shows
 * below it. The content is cut off at the panel's edge, and brings its own padding.
 *
 * The bay throws [Theme.elevation].md of shadow, onto which it travels as [press] goes to one. It
 * is print, so it has no semantics of its own; what stands on it keeps its own.
 */
@Composable
fun ShelfBay(
  modifier: Modifier = Modifier,
  press: State<Float>? = null,
  content: @Composable () -> Unit,
) {
  val shape = Theme.shapes.sm
  val elevation = Theme.elevation.md
  val shadow = Theme.colors.shadow
  val outline = Theme.colors.outline
  val paper = Ground.Paper.colors
  val rule = Theme.borders.regular
  val plank = shelfPlankHeight()
  CompositionLocalProvider(LocalColors provides paper, LocalContentColor provides paper.content) {
    Layout(
      content = {
        BayPlank()
        Box { content() }
      },
      modifier =
        modifier
          .then(
            if (press != null) {
              Modifier.pressIntoShadow(press, elevation, shape, shadow, ShadowCast.Diagonal)
            } else {
              Modifier.offsetShadow(elevation, shape, shadow)
            },
          ).clip(shape)
          .background(paper.ground)
          // A border is drawn over the content, so what runs to the panel's edge goes behind it.
          .border(rule, outline, shape),
    ) { measurables, constraints ->
      val loose = constraints.copy(minWidth = 0, minHeight = 0)
      val standing = measurables[1].measure(loose)
      val width = if (constraints.hasBoundedWidth) constraints.maxWidth else standing.width
      val plankHeight = plank.roundToPx()
      val board = measurables[0].measure(Constraints.fixed(width, plankHeight))
      val marked = standing[ShelfLine]
      val line = if (marked == AlignmentLine.Unspecified) standing.height else marked
      val height = max(standing.height, line + plankHeight)
      layout(width, constraints.constrainHeight(height)) {
        board.place(0, line)
        standing.place(0, 0)
      }
    }
  }
}

/** A shelf's plank alone, for what stands in the open and not in a bay: white, outlined, with a hard shadow. */
@Composable
fun ShelfPlank(modifier: Modifier = Modifier) {
  Surface(
    modifier = modifier.fillMaxWidth().height(shelfPlankHeight()).clearAndSetSemantics {},
    shape = RectangleShape,
    elevation = Theme.elevation.sm,
  ) {}
}

/** The plank across a bay: white between two ink rules. The lower rule lies on the bay's outline when the plank is its foot. */
@Composable
private fun BayPlank() {
  val rule = Theme.borders.regular
  val outline = Theme.colors.outline
  val face = Theme.colors.surface
  Box(
    Modifier.clearAndSetSemantics {}.drawBehind {
      val line = rule.toPx()
      drawRect(face)
      drawRect(outline, size = Size(size.width, line))
      drawRect(outline, topLeft = Offset(0f, size.height - line), size = Size(size.width, line))
    },
  )
}

@Preview(widthDp = 390)
@Composable
private fun ShelfBayPreview() {
  Theme {
    Ground(Ground.Till) {
      Column(
        Modifier.padding(Theme.spacing.md).padding(end = Theme.elevation.md),
        verticalArrangement = Arrangement.spacedBy(Theme.spacing.lg),
      ) {
        // Boxes standing on the foot of the bay, the last cut off at its edge.
        ShelfBay(Modifier.fillMaxWidth()) {
          Row(
            Modifier.padding(start = Theme.spacing.md, top = Theme.spacing.md),
            horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
          ) {
            Pack.of(PackKind.Decks).take(3).forEach {
              PackBox(it, Modifier.width(Theme.sizes.packBoxFloor))
            }
          }
        }
        // Boxes that mark where they stand, with a ticket each on the shelf's edge.
        ShelfBay(Modifier.fillMaxWidth()) {
          Row(
            Modifier.padding(horizontal = Theme.spacing.md).padding(top = Theme.spacing.md),
            horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
          ) {
            listOf(Pack.RecRoom, Pack.Combo).forEach { pack ->
              Column(Modifier.weight(1f)) {
                PackBox(pack, Modifier.fillMaxWidth().standsOnShelf())
                Spacer(Modifier.height(shelfPlankHeight()))
                Text("A line about it", Modifier.padding(vertical = Theme.spacing.xs), style = Theme.typography.caption)
              }
            }
          }
        }
        // An empty shelf.
        ShelfBay(Modifier.fillMaxWidth()) {
          Spacer(Modifier.height(Theme.sizes.packBoxFloor))
        }
        ShelfPlank()
      }
    }
  }
}
