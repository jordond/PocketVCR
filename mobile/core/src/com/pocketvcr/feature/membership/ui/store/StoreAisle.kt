package com.pocketvcr.feature.membership.ui.store

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.core.model.membership.Standing
import com.pocketvcr.core.model.store.Pack
import com.pocketvcr.core.model.store.PackKind
import com.pocketvcr.designsystem.kit.foundation.pressablePrint
import com.pocketvcr.designsystem.kit.foundation.rememberPressProgress
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.feature.membership.ui.packCount
import com.pocketvcr.feature.membership.ui.previewMember
import com.pocketvcr.feature.membership.ui.previewSomePacks
import com.pocketvcr.feature.membership.ui.text
import com.pocketvcr.ui.copy.label
import com.pocketvcr.ui.store.HangingSign
import com.pocketvcr.ui.store.PackBox
import com.pocketvcr.ui.store.PackBoxAspect
import com.pocketvcr.ui.store.StoreBay
import com.pocketvcr.ui.store.artColor
import org.jetbrains.compose.resources.stringResource

/**
 * One button to the kind's category, announced as its name and count. The boxes say nothing.
 */
@Composable
internal fun StoreAisle(
  kind: PackKind,
  packs: List<Pack>,
  count: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val press = rememberPressProgress(interactionSource)
  // The bay's outline lies over its content, so what stands in it starts past the outline.
  val side = Theme.spacing.sm + Theme.borders.regular
  Column(
    modifier.pressablePrint(interactionSource, onClick),
    verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
  ) {
    HangingSign(name = stringResource(kind.label), count = count, color = kind.artColor, press = press)
    StoreBay(Modifier.fillMaxWidth(), press = press) {
      Row(
        Modifier
          .clearAndSetSemantics {}
          // The row is as wide as its boxes however many there are, and the bay cuts it off.
          .wrapContentWidth(Alignment.Start, unbounded = true)
          .padding(start = side, top = side, bottom = side),
        horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
      ) {
        packs.forEach { PackBox(it, Modifier.width(Theme.sizes.packBoxFloor)) }
        // An empty shelf is as tall as one with boxes on it.
        if (packs.isEmpty()) Spacer(Modifier.width(Theme.sizes.packBoxFloor).aspectRatio(PackBoxAspect))
      }
    }
  }
}

private class PreviewStoreAisle(
  val kind: PackKind,
  val standing: Standing = Standing(),
  val empty: Boolean = false,
)

private class StoreAisleProvider : PreviewParameterProvider<PreviewStoreAisle> {
  override val values =
    PackKind.entries.asSequence().map { PreviewStoreAisle(it) } +
      sequenceOf(
        PreviewStoreAisle(PackKind.Decks, previewMember(previewSomePacks())),
        PreviewStoreAisle(PackKind.Decks, empty = true),
      )
}

@Composable
private fun StoreAisleOf(aisle: PreviewStoreAisle) {
  PreviewTheme(Ground.Till, fillWindow = false) {
    val sold = if (aisle.empty) emptyList() else Pack.of(aisle.kind).filter { it.sold }
    StoreAisle(
      kind = aisle.kind,
      packs = sold,
      count = packCount(sold, aisle.standing).text(),
      onClick = {},
    )
  }
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun StoreAislePreview(
  @PreviewParameter(StoreAisleProvider::class) aisle: PreviewStoreAisle,
) {
  StoreAisleOf(aisle)
}

@LargeTextPreview
@Composable
private fun StoreAisleLargeTextPreview() {
  StoreAisleOf(PreviewStoreAisle(PackKind.Decks))
}
