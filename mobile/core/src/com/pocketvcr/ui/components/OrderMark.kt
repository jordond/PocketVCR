package com.pocketvcr.ui.components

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
import com.pocketvcr.ui.kit.Text
import com.pocketvcr.ui.theme.Theme

/** What an [OrderMark] shows. */
@Immutable
sealed interface OrderMarkKind {
  /** A video's place in the order, in the highlight. */
  data class Numbered(
    val number: Int,
  ) : OrderMarkKind

  /** An empty ring: the video can be picked. */
  data object Empty : OrderMarkKind

  /** A number on white: the video has a place but is not ready yet. */
  data class NotReady(
    val number: Int,
  ) : OrderMarkKind

  /** White and muted, with "!" in place of a number: the video is gone. */
  data object Gone : OrderMarkKind
}

/**
 * The number on a picked video and on a row of a tape's list: a circle in the highlight with an
 * outline and the number in the display face. It says nothing to a screen reader, because whoever
 * places it describes the whole cell or row.
 */
@Composable
fun OrderMark(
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

private class OrderMarkProvider : PreviewParameterProvider<List<OrderMarkKind>> {
  override val values =
    sequenceOf(
      List(MostPreviewed) { OrderMarkKind.Numbered(it + 1) },
      listOf(OrderMarkKind.Empty, OrderMarkKind.NotReady(4), OrderMarkKind.Gone),
    )
}

private const val MostPreviewed = 12

@Preview
@Composable
private fun OrderMarkPreview(
  @PreviewParameter(OrderMarkProvider::class) kinds: List<OrderMarkKind>,
) {
  Theme {
    Row(Modifier.background(Theme.colors.ground).padding(Theme.spacing.md)) {
      kinds.forEach { OrderMark(it, Modifier.padding(Theme.spacing.xxs)) }
    }
  }
}
