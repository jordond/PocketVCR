package com.pocketvcr.ui.store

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
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.constrainHeight
import com.pocketvcr.core.model.store.Pack
import com.pocketvcr.core.model.store.PackKind
import com.pocketvcr.designsystem.kit.foundation.ProvideGround
import com.pocketvcr.designsystem.kit.foundation.Surface
import com.pocketvcr.designsystem.kit.foundation.pressableShadow
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.designsystem.theme.colors
import kotlin.math.max

// The lowest mark wins.
private val ShelfLine = HorizontalAlignmentLine(::max)

/**
 * Runs the bay's plank under this, and hangs what follows it in the same column below the plank. Leave
 * [storePlankHeight] between the two for the plank to show through.
 */
internal fun Modifier.standsOnShelf(): Modifier =
  layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    layout(placeable.width, placeable.height, mapOf(ShelfLine to placeable.height)) {
      placeable.place(0, 0)
    }
  }

@Composable
internal fun storePlankHeight() = Theme.sizes.shelfPlank + Theme.borders.regular * 2

/**
 * Runs the plank along the bay's foot, unless something in [content] [standsOnShelf]. The content is cut off at the
 * panel's edge, and brings its own padding. The bay has no semantics of its own: what stands on it keeps its own.
 * Leave `Theme.elevation.md` past its right edge and under it for the shadow.
 */
@Composable
internal fun StoreBay(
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
  val plank = storePlankHeight()
  ProvideGround(Ground.Paper) {
    Layout(
      content = {
        BayPlank()
        Box { content() }
      },
      modifier =
        modifier
          .pressableShadow(press, elevation, shape, shadow)
          .clip(shape)
          .background(paper.ground)
          // Drawn over the content, so what runs to the panel's edge goes behind it.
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

@Composable
internal fun StorePlank(modifier: Modifier = Modifier) {
  Surface(
    modifier = modifier.fillMaxWidth().height(storePlankHeight()).clearAndSetSemantics {},
    shape = RectangleShape,
    elevation = Theme.elevation.sm,
  ) {}
}

// The lower rule lies on the bay's outline when the plank is its foot.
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

private enum class PreviewStoreBay { OnFoot, OnShelf, Empty }

private class StoreBayProvider : PreviewParameterProvider<PreviewStoreBay> {
  override val values = PreviewStoreBay.entries.asSequence()
}

@Composable
private fun StoreBaySample(bay: PreviewStoreBay) {
  Column(
    Modifier.padding(Theme.spacing.md).padding(end = Theme.elevation.md),
    verticalArrangement = Arrangement.spacedBy(Theme.spacing.lg),
  ) {
    StoreBay(Modifier.fillMaxWidth()) {
      when (bay) {
        PreviewStoreBay.OnFoot -> {
          Row(
            Modifier.padding(start = Theme.spacing.md, top = Theme.spacing.md),
            horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
          ) {
            Pack.of(PackKind.Decks).take(3).forEach {
              PackBox(it, Modifier.width(Theme.sizes.packBoxFloor))
            }
          }
        }
        PreviewStoreBay.OnShelf -> {
          Row(
            Modifier.padding(horizontal = Theme.spacing.md).padding(top = Theme.spacing.md),
            horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
          ) {
            listOf(Pack.RecRoom, Pack.Combo).forEach { pack ->
              Column(Modifier.weight(1f)) {
                PackBox(pack, Modifier.fillMaxWidth().standsOnShelf())
                Spacer(Modifier.height(storePlankHeight()))
                Text("A line about it", Modifier.padding(vertical = Theme.spacing.xs), style = Theme.typography.caption)
              }
            }
          }
        }
        PreviewStoreBay.Empty -> {
          Spacer(Modifier.height(Theme.sizes.packBoxFloor))
        }
      }
    }
    StorePlank()
  }
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun StoreBayPreview(
  @PreviewParameter(StoreBayProvider::class) bay: PreviewStoreBay,
) {
  PreviewTheme(ground = Ground.Till, fillWindow = false) { StoreBaySample(bay) }
}

@LargeTextPreview
@Composable
private fun StoreBayLargeTextPreview() {
  PreviewTheme(ground = Ground.Till, fillWindow = false) { StoreBaySample(PreviewStoreBay.OnShelf) }
}
