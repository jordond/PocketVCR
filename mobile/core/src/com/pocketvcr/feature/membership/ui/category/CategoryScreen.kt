package com.pocketvcr.feature.membership.ui.category

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.core.domain.membership.Standing
import com.pocketvcr.core.domain.membership.StorePrices
import com.pocketvcr.core.domain.store.DisplayPrice
import com.pocketvcr.core.domain.store.Ownership
import com.pocketvcr.core.domain.store.Pack
import com.pocketvcr.core.domain.store.PackKind
import com.pocketvcr.core.domain.store.StoreItem
import com.pocketvcr.core.domain.store.offersBundle
import com.pocketvcr.core.domain.store.offersTheStore
import com.pocketvcr.feature.membership.domain.Purchase
import com.pocketvcr.feature.membership.ui.ItemStanding
import com.pocketvcr.feature.membership.ui.Offer
import com.pocketvcr.feature.membership.ui.Prices
import com.pocketvcr.feature.membership.ui.SaleAction
import com.pocketvcr.feature.membership.ui.bundleCopy
import com.pocketvcr.feature.membership.ui.components.ItemTag
import com.pocketvcr.feature.membership.ui.components.PurchaseNoticeDialog
import com.pocketvcr.feature.membership.ui.components.SaleFooter
import com.pocketvcr.feature.membership.ui.itemStanding
import com.pocketvcr.feature.membership.ui.offerOf
import com.pocketvcr.feature.membership.ui.packStanding
import com.pocketvcr.feature.membership.ui.rememberSaleDispatcher
import com.pocketvcr.feature.membership.ui.store.StoreModel
import com.pocketvcr.feature.membership.ui.tagline
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.action_back
import com.pocketvcr.resources.category_own
import com.pocketvcr.resources.category_own_unpriced
import com.pocketvcr.resources.store_tagline_offline
import com.pocketvcr.resources.store_try_again
import com.pocketvcr.ui.components.BundleBox
import com.pocketvcr.ui.components.HangingSign
import com.pocketvcr.ui.components.PackBox
import com.pocketvcr.ui.components.ShelfBay
import com.pocketvcr.ui.components.artColor
import com.pocketvcr.ui.components.bundleTitle
import com.pocketvcr.ui.components.label
import com.pocketvcr.ui.components.line
import com.pocketvcr.ui.components.shelfPlankHeight
import com.pocketvcr.ui.components.standsOnShelf
import com.pocketvcr.ui.icons.Icons
import com.pocketvcr.ui.kit.Button
import com.pocketvcr.ui.kit.ButtonSize
import com.pocketvcr.ui.kit.ButtonVariant
import com.pocketvcr.ui.kit.CounterFoot
import com.pocketvcr.ui.kit.FittedText
import com.pocketvcr.ui.kit.Ground
import com.pocketvcr.ui.kit.IconButton
import com.pocketvcr.ui.kit.Text
import com.pocketvcr.ui.kit.rememberPressProgress
import com.pocketvcr.ui.kit.safePadding
import com.pocketvcr.ui.kit.scrollUnderBars
import com.pocketvcr.ui.locals.LocalAppNavigator
import com.pocketvcr.ui.theme.Ground
import com.pocketvcr.ui.theme.Theme
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberDispatcher
import dev.stateholder.dispatcher.rememberRelay
import dev.stateholder.extensions.collectAsState
import dev.zacsweers.metrox.viewmodel.metroViewModel
import org.jetbrains.compose.resources.stringResource

private const val MinSlotsPerShelf = 2

/**
 * A category lists what the store knows of one kind, which is what the store's own model holds,
 * and sells the kind's bundle at its foot.
 */
@Composable
internal fun CategoryScreen(
  kind: PackKind,
  model: StoreModel = metroViewModel(),
  bundleModel: BundleModel = metroViewModel(),
) {
  val navigator = LocalAppNavigator.current
  val state by model.collectAsState()
  val bundle by bundleModel.collectAsState()
  LaunchedEffect(bundleModel, kind) { bundleModel.open(kind) }
  val sale = rememberSaleDispatcher(bundleModel, bundle.offer)

  val dispatcher =
    rememberDispatcher<CategoryAction> { action ->
      when (action) {
        CategoryAction.Back -> sale(SaleAction.Back)
        CategoryAction.RetryPrices -> model.loadPrices()
        is CategoryAction.OpenPack -> navigator.toPack(action.pack)
        CategoryAction.OpenOwnStore -> navigator.toOwnStore()
      }
    }

  CategoryScreen(
    kind = kind,
    standing = state.standing,
    prices = state.prices,
    stocked = state.stocked,
    inUse = state.inUse,
    bundle = bundle.offer,
    purchase = bundle.purchase,
    checkingHold = bundle.checkingHold,
    dispatcher = dispatcher,
    sale = sale,
  )
}

/**
 * One kind of pack (screens.md section 10f): its name on a hanging sign, then the included pack
 * and each that is sold as boxes on shelves, and the kind's bundle on the counter.
 */
@Composable
internal fun CategoryScreen(
  kind: PackKind,
  standing: Standing,
  prices: Prices,
  stocked: Set<Pack>,
  inUse: Set<Pack>,
  bundle: Offer,
  purchase: Purchase,
  checkingHold: Boolean,
  dispatcher: Dispatcher<CategoryAction>,
  sale: Dispatcher<SaleAction>,
  modifier: Modifier = Modifier,
) {
  val offline = prices == Prices.Unavailable
  val ownTheStore = stocked.offersTheStore() && !standing.ownership.ownsTheStore
  val bundled = bundle != Offer.Owned && stocked.offersBundle(kind, standing)
  val foot = bundled || ownTheStore
  Ground(Ground.Till, modifier = modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize()) {
      Column(
        modifier =
          Modifier
            .weight(1f)
            .scrollUnderBars(
              rememberScrollState(),
              if (foot) WindowInsetsSides.Top else WindowInsetsSides.Vertical,
            ).padding(horizontal = Theme.spacing.screenSide)
            .padding(vertical = Theme.spacing.md),
        verticalArrangement = Arrangement.spacedBy(Theme.spacing.md),
      ) {
        IconButton(
          icon = Icons.Back,
          contentDescription = stringResource(Res.string.action_back),
          onClick = dispatcher.rememberRelay(CategoryAction.Back),
          enabled = bundle != Offer.Buying,
          elevation = Theme.elevation.sm,
        )
        // The shadows of the sign and the shelves hang past their right edge, so each leaves them room.
        HangingSign(
          name = stringResource(kind.label),
          count = null,
          color = kind.artColor,
          modifier = Modifier.padding(end = Theme.elevation.md),
          title = true,
        )
        Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs)) {
          Text(
            if (offline) Res.string.store_tagline_offline else kind.tagline,
            style = Theme.typography.body,
          )
          if (offline) {
            Button(
              text = Res.string.store_try_again,
              onClick = dispatcher.rememberRelay(CategoryAction.RetryPrices),
              variant = ButtonVariant.Outline,
              size = ButtonSize.Small,
              elevation = Theme.elevation.sm,
            )
          }
        }
        CategoryShelves(
          kind = kind,
          packs = Pack.of(kind).filter { it in stocked },
          standing = standing,
          prices = prices,
          inUse = inUse,
          bundle = bundle.takeIf { bundled },
          onOpen = { dispatcher(CategoryAction.OpenPack(it)) },
          onBuyBundle = sale.rememberRelay(SaleAction.Buy),
          modifier = Modifier.padding(end = Theme.elevation.md),
        )
      }
      if (foot) {
        CounterFoot {
          Column(
            Modifier.safePadding(WindowInsetsSides.Horizontal).padding(vertical = Theme.spacing.md),
            verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
          ) {
            if (bundled) {
              SaleFooter(
                offer = bundle,
                copy = kind.bundleCopy,
                checkingHold = checkingHold,
                onBuy = sale.rememberRelay(SaleAction.Buy),
                onCheckHold = sale.rememberRelay(SaleAction.CheckHold),
                onRetry = sale.rememberRelay(SaleAction.RetryPrice),
              )
            }
            if (ownTheStore) {
              OwnTheStoreFoot(
                price = (itemStanding(StoreItem.OwnTheStore, standing, prices) as? ItemStanding.Price)?.price,
                onClick = dispatcher.rememberRelay(CategoryAction.OpenOwnStore),
                // Beside the bundle it is the second way to buy, so it steps back.
                variant = if (bundled) ButtonVariant.Outline else ButtonVariant.Primary,
              )
            }
          }
        }
      }
    }
  }
  PurchaseNoticeDialog(
    purchase = purchase,
    onClose = sale.rememberRelay(SaleAction.DismissNotice),
    onRetry = sale.rememberRelay(SaleAction.BuyAgain),
  )
}

/**
 * The kind's [packs] as boxes on shelves, as many to a shelf as the width holds and two at least.
 * A place left over on the last shelf holds the kind's [bundle] as a boxed set, which buys it as
 * the counter's button does; with no bundle on offer the place is empty.
 */
@Composable
private fun CategoryShelves(
  kind: PackKind,
  packs: List<Pack>,
  standing: Standing,
  prices: Prices,
  inUse: Set<Pack>,
  bundle: Offer?,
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
        ShelfBay(Modifier.fillMaxWidth()) {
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
                enabled = bundle is Offer.Buy,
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

/**
 * One place on a shelf, which is one button: the [box] standing on the plank, and under the plank,
 * on the shelf's edge, its [ticket]. The box travels onto its shade while the place is pressed,
 * and the place is announced as what the box and the ticket say.
 */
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
    Spacer(Modifier.height(shelfPlankHeight()))
    Column(
      Modifier.padding(top = Theme.spacing.xs, bottom = Theme.spacing.sm),
      horizontalAlignment = Alignment.Start,
      verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
      content = ticket,
    )
  }
}

@Composable
private fun OwnTheStoreFoot(
  price: DisplayPrice?,
  onClick: () -> Unit,
  variant: ButtonVariant,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier.padding(horizontal = Theme.spacing.screenSide).padding(end = Theme.elevation.sm),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
  ) {
    Button(onClick = onClick, size = ButtonSize.Large, variant = variant, fullWidth = true) {
      // The label carries the price, so on a narrow phone it shrinks to stay whole on its one line.
      FittedText(
        text =
          if (price == null) {
            stringResource(Res.string.category_own_unpriced)
          } else {
            stringResource(Res.string.category_own, price.formatted)
          },
        maxLines = 1,
      )
    }
  }
}

private class CategoryBoard(
  val kind: PackKind,
  val standing: Standing = Standing(),
  val prices: Prices = Prices.Loaded(PreviewPrices),
)

private val PreviewPrices =
  StorePrices(
    StoreItem.all.associateWith {
      DisplayPrice(
        if (it ==
          StoreItem.OwnTheStore
        ) {
          "USD 14.99"
        } else {
          "USD 1.99"
        },
      )
    },
  )

/** The four boards, then one with a pack owned and one on hold, the store owned, and the store silent. */
private class CategoryBoardProvider : PreviewParameterProvider<CategoryBoard> {
  override val values =
    PackKind.entries.asSequence().map { CategoryBoard(it) } +
      sequenceOf(
        CategoryBoard(
          PackKind.Decks,
          Standing(
            ownership = Ownership(packs = setOf(Pack.Combo)),
            holds = setOf(StoreItem.OfPack(Pack.Camcorder)),
          ),
        ),
        CategoryBoard(PackKind.Decks, Standing(ownership = Ownership(ownsTheStore = true))),
        CategoryBoard(PackKind.Decks, prices = Prices.Loading),
        CategoryBoard(PackKind.Decks, prices = Prices.Unavailable),
      )
}

@Preview
@Composable
private fun CategoryScreenPreview(
  @PreviewParameter(CategoryBoardProvider::class) board: CategoryBoard,
) {
  CategoryBoardPreview(board)
}

/** A narrow phone: two boxes to a shelf still, each narrower. */
@Preview(widthDp = 320)
@Composable
private fun CategoryScreenNarrowPreview() {
  CategoryBoardPreview(CategoryBoard(PackKind.Decks))
}

/** A wide window: more boxes to a shelf, and the bundle's box in the place left over. */
@Preview(widthDp = 840)
@Composable
private fun CategoryScreenWidePreview() {
  CategoryBoardPreview(CategoryBoard(PackKind.Sleeves))
}

/** The largest text: the sign, the labels and the tickets grow or fit, and no text is cut. */
@Preview(fontScale = 2f)
@Composable
private fun CategoryScreenLargeTextPreview() {
  CategoryBoardPreview(CategoryBoard(PackKind.Decks))
}

@Composable
private fun CategoryBoardPreview(board: CategoryBoard) {
  Theme {
    CategoryScreen(
      kind = board.kind,
      standing = board.standing,
      prices = board.prices,
      stocked = Pack.entries.toSet(),
      inUse = setOf(Pack.Rental),
      bundle = offerOf(StoreItem.Bundle(board.kind), board.standing, board.prices, Purchase.Idle),
      purchase = Purchase.Idle,
      checkingHold = false,
      dispatcher = {},
      sale = {},
    )
  }
}
