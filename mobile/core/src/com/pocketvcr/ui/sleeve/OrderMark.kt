package com.pocketvcr.ui.sleeve

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.core.model.tape.TapeLimits
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Theme

@Immutable
internal sealed interface OrderMarkKind {
  data class Numbered(
    val number: Int,
  ) : OrderMarkKind

  /**
   * Marks a video that can be picked.
   */
  data object Empty : OrderMarkKind

  /**
   * Marks a video that has a place but is not ready yet.
   */
  data class NotReady(
    val number: Int,
  ) : OrderMarkKind

  data object Gone : OrderMarkKind
}

/**
 * Says nothing to a screen reader: whoever places it describes the whole cell or row.
 */
@Composable
internal fun OrderMark(
  kind: OrderMarkKind,
  modifier: Modifier = Modifier,
) {
  val colors = Theme.colors
  val fill =
    when (kind) {
      is OrderMarkKind.Numbered -> colors.highlight
      else -> colors.surface
    }
  val ink =
    when (kind) {
      OrderMarkKind.Gone -> colors.contentMuted
      else -> colors.outline
    }
  val text =
    when (kind) {
      is OrderMarkKind.Numbered -> kind.number.toString()
      is OrderMarkKind.NotReady -> kind.number.toString()
      OrderMarkKind.Gone -> GoneGlyph
      OrderMarkKind.Empty -> ""
    }
  Box(
    modifier =
      modifier
        .size(Theme.sizes.orderMark)
        .background(fill, Theme.shapes.circle)
        .border(Theme.borders.regular, ink, Theme.shapes.circle)
        .clearAndSetSemantics { },
    contentAlignment = Alignment.Center,
  ) {
    if (text.isNotEmpty()) {
      Text(
        text,
        color = if (kind is OrderMarkKind.Numbered) colors.onHighlight else ink,
        style = Theme.typography.tag,
        maxLines = 1,
      )
    }
  }
}

private const val GoneGlyph = "!"

private class PreviewOrderMark(
  val kinds: List<OrderMarkKind>,
  val ground: Ground = Ground.Aisle,
)

private class OrderMarkProvider : PreviewParameterProvider<PreviewOrderMark> {
  override val values =
    sequenceOf(
      PreviewOrderMark(List(TapeLimits.MostVideos) { OrderMarkKind.Numbered(it + 1) }),
      PreviewOrderMark(listOf(OrderMarkKind.Empty, OrderMarkKind.NotReady(4), OrderMarkKind.Gone)),
      PreviewOrderMark(listOf(OrderMarkKind.Numbered(1), OrderMarkKind.Empty, OrderMarkKind.Gone), Ground.Night),
    )
}

@Composable
private fun OrderMarkSamples(mark: PreviewOrderMark) {
  Row(Modifier.padding(Theme.spacing.md)) {
    mark.kinds.forEach { OrderMark(it, Modifier.padding(Theme.spacing.xxs)) }
  }
}

@Preview
@Composable
private fun OrderMarkPreview(
  @PreviewParameter(OrderMarkProvider::class) mark: PreviewOrderMark,
) {
  PreviewTheme(ground = mark.ground, fillWindow = false) { OrderMarkSamples(mark) }
}

@LargeTextPreview
@Composable
private fun OrderMarkLargeTextPreview() {
  PreviewTheme(ground = Ground.Aisle, fillWindow = false) {
    OrderMarkSamples(PreviewOrderMark(List(TapeLimits.MostVideos) { OrderMarkKind.Numbered(it + 1) }))
  }
}
