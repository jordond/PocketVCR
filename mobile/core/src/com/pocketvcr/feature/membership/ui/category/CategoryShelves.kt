package com.pocketvcr.feature.membership.ui.category

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.core.domain.store.PricesState
import com.pocketvcr.core.model.membership.Standing
import com.pocketvcr.core.model.store.Pack
import com.pocketvcr.core.model.store.PackKind
import com.pocketvcr.core.model.store.StoreItem
import com.pocketvcr.designsystem.kit.button.Button
import com.pocketvcr.designsystem.kit.foundation.rememberPressProgress
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.feature.membership.ui.ItemOffer
import com.pocketvcr.feature.membership.ui.components.ItemTag
import com.pocketvcr.feature.membership.ui.itemStanding
import com.pocketvcr.feature.membership.ui.packStanding
import com.pocketvcr.feature.membership.ui.previewPrice
import com.pocketvcr.feature.membership.ui.previewPrices
import com.pocketvcr.ui.copy.bundleTitle
import com.pocketvcr.ui.copy.line
import com.pocketvcr.ui.store.BundleBox
import com.pocketvcr.ui.store.PackBox
import com.pocketvcr.ui.store.StoreBay
import com.pocketvcr.ui.store.artColor
import com.pocketvcr.ui.store.standsOnShelf
import com.pocketvcr.ui.store.storePlankHeight
import org.jetbrains.compose.resources.stringResource

private const val MinSlotsPerShelf = 2

/**
 * Stands two [packs] to a shelf at least. A place left over on the last shelf holds the kind's [bundle] as
 * a boxed set, which buys it as the counter's button does, or is empty with no bundle on offer.
 */
@Composable
internal fun CategoryShelves(
  kind: PackKind,
  packs: List<Pack>,
  standing: Standing,
  prices: PricesState,
  inUse: Set<Pack>,
  bundle: ItemOffer?,
  onOpen: (Pack) -> Unit,
  onBuyBundle: () -> Unit,
  modifier: Modifier = Modifier,
) {
  // The bay's outline lies over its content, so what stands in it starts past the outline.
  val side = Theme.spacing.sm + Theme.borders.regular
  val gap = Theme.spacing.sm
  BoxWithConstraints(modifier.fillMaxWidth()) {
    val inside = maxWidth - side * 2
    val perShelf = ((inside + gap) / (Theme.sizes.packBoxSlotMin + gap)).toInt().coerceAtLeast(MinSlotsPerShelf)
    Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.lg)) {
      packs.chunked(perShelf).forEach { shelf ->
        StoreBay(Modifier.fillMaxWidth()) {
          Row(
            Modifier.padding(horizontal = side).padding(top = side),
            horizontalArrangement = Arrangement.spacedBy(gap),
          ) {
            shelf.forEach { pack ->
              ShelfSlot(
                onClick = { onOpen(pack) },
                modifier = Modifier.weight(1f),
                box = { press -> PackBox(pack, Modifier.fillMaxWidth().standsOnShelf(), press) },
              ) {
                Text(pack.line, style = Theme.typography.caption)
                ItemTag(packStanding(pack, standing, prices, inUse))
              }
            }
            var empty = perShelf - shelf.size
            if (empty > 0 && bundle != null) {
              empty -= 1
              ShelfSlot(
                onClick = onBuyBundle,
                modifier = Modifier.weight(1f),
                enabled = bundle is ItemOffer.Buy,
                box = { press ->
                  BundleBox(
                    title = stringResource(kind.bundleTitle),
                    color = kind.artColor,
                    modifier = Modifier.fillMaxWidth().standsOnShelf(),
                    press = press,
                  )
                },
              ) {
                ItemTag(itemStanding(StoreItem.Bundle(kind), standing, prices))
              }
            }
            repeat(empty) { Spacer(Modifier.weight(1f)) }
          }
        }
      }
    }
  }
}

// The box travels onto its shade while pressed, and the place is announced as what the box and ticket say.
@Composable
private fun ShelfSlot(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  box: @Composable (press: State<Float>) -> Unit,
  ticket: @Composable ColumnScope.() -> Unit,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val press = rememberPressProgress(interactionSource)
  Column(
    modifier.clickable(
      interactionSource = interactionSource,
      indication = null,
      enabled = enabled,
      role = Role.Button,
      onClick = onClick,
    ),
  ) {
    box(press)
    // The plank shows through here.
    Spacer(Modifier.height(storePlankHeight()))
    Column(
      Modifier.padding(top = Theme.spacing.xs, bottom = Theme.spacing.sm),
      horizontalAlignment = Alignment.Start,
      verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
      content = ticket,
    )
  }
}

private class PreviewCategoryShelves(
  val kind: PackKind,
  val prices: PricesState = PricesState.Loaded(previewPrices()),
  val bundled: Boolean = true,
)

private class CategoryShelvesProvider : PreviewParameterProvider<PreviewCategoryShelves> {
  override val values =
    PackKind.entries.asSequence().map { PreviewCategoryShelves(it) } +
      sequenceOf(
        PreviewCategoryShelves(PackKind.Decks, bundled = false),
        PreviewCategoryShelves(PackKind.Decks, prices = PricesState.Loading),
      )
}

@Composable
private fun CategoryShelvesOf(shelves: PreviewCategoryShelves) {
  PreviewTheme(Ground.Till, fillWindow = false) {
    CategoryShelves(
      kind = shelves.kind,
      packs = Pack.of(shelves.kind).filterNot { it.included },
      standing = Standing(),
      prices = shelves.prices,
      inUse = setOf(Pack.RecRoom),
      bundle = ItemOffer.Buy(previewPrice(StoreItem.Bundle(shelves.kind))).takeIf { shelves.bundled },
      onOpen = {},
      onBuyBundle = {},
    )
  }
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun CategoryShelvesPreview(
  @PreviewParameter(CategoryShelvesProvider::class) shelves: PreviewCategoryShelves,
) {
  CategoryShelvesOf(shelves)
}

@Preview(widthDp = PreviewSizes.PhoneSmallWidth)
@Composable
private fun CategoryShelvesSmallPreview() {
  CategoryShelvesOf(PreviewCategoryShelves(PackKind.Decks))
}

@LargeTextPreview
@Composable
private fun CategoryShelvesLargeTextPreview() {
  CategoryShelvesOf(PreviewCategoryShelves(PackKind.Decks))
}
